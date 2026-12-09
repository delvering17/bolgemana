package com.bolgemana.mail.digest;

import com.bolgemana.mail.digest.DigestDeliveries.Reservation;
import com.bolgemana.mail.digest.DigestDeliveries.DigestEmail;
import com.bolgemana.mail.digest.DigestDeliveryException.Stage;
import org.eclipse.angus.mail.util.MailConnectException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessagePreparator;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
public class DailyDigestService {

    private static final Logger log = LoggerFactory.getLogger(DailyDigestService.class);

    private final DigestContentReader contentReader;
    private final DigestDeliveries deliveries;
    private final DigestMail digestMail;
    private final JavaMailSender smtp;

    DailyDigestService(DigestContentReader contentReader, DigestDeliveries deliveries, DigestMail digestMail,
                       JavaMailSender smtp) {
        this.contentReader = contentReader;
        this.deliveries = deliveries;
        this.digestMail = digestMail;
        this.smtp = smtp;
    }

    public DigestSendSummary sendFor(LocalDate date) {
        int sent = 0;
        int skipped = 0;
        int failed = 0;
        for (Long subscriberId : contentReader.findRecipientIds(date)) {
            try {
                Reservation reservation = deliveries.reserve(subscriberId, date).orElse(null);
                if (reservation == null) {
                    skipped++;
                    continue;
                }
                if (reservation.awaitingConfirmation()) {
                    continue;
                }
                Optional<DigestEmail> emailToSend = deliveries.startSending(subscriberId, reservation.deliveryId());
                if (emailToSend.isEmpty()) {
                    skipped++;
                    continue;
                }
                DigestEmail email = emailToSend.orElseThrow();
                submitToSmtp(email, date);
                recordSent(email.deliveryId());
                sent++;
            } catch (DigestDeliveryException e) {
                if (e.stage() != Stage.SMTP_CONFIRMATION) {
                    failed++;
                }
                log.warn("[다이제스트] 발송 처리 deliveryId={}, date={}, reason={}", e.deliveryId(), date, e.diagnostic());
            } catch (RuntimeException e) {
                failed++;
                log.warn("[다이제스트] 발송 선점 실패 subscriberId={}, date={}, cause={}",
                        subscriberId, date, e.getClass().getSimpleName());
            }
        }
        List<Long> unconfirmedIds = deliveries.findUnconfirmedIds(date);
        if (!unconfirmedIds.isEmpty()) {
            log.warn("[다이제스트] SMTP 결과 확인 필요 date={}, count={}, deliveryIds={}", date, unconfirmedIds.size(), unconfirmedIds);
        }
        return new DigestSendSummary(sent, skipped, failed, unconfirmedIds);
    }

    private void submitToSmtp(DigestEmail email, LocalDate date) {
        Long deliveryId = email.deliveryId();
        MimeMessagePreparator message;
        try {
            message = digestMail.prepare(date, email.recipient(), email.manageToken(), email.content().toolUpdates());
        } catch (RuntimeException e) {
            throw recordFailure(deliveryId, Stage.MESSAGE_PREPARATION, e);
        }

        try {
            smtp.send(message);
        } catch (MailParseException | MailPreparationException e) {
            throw recordFailure(deliveryId, Stage.MESSAGE_PREPARATION, e);
        } catch (MailAuthenticationException e) {
            throw recordFailure(deliveryId, Stage.SMTP_AUTHENTICATION, e);
        } catch (RuntimeException e) {
            if (e instanceof MailSendException sendFailure && sendFailure.getCause() instanceof MailConnectException) {
                throw recordFailure(deliveryId, Stage.SMTP_CONNECTION, e);
            }
            // SMTP는 메시지를 수락한 뒤에도 연결 종료 과정에서 예외를 반환할 수 있다.
            throw new DigestDeliveryException(deliveryId, Stage.SMTP_CONFIRMATION, e);
        }
    }

    private void recordSent(Long deliveryId) {
        try {
            deliveries.sent(deliveryId);
        } catch (RuntimeException e) {
            throw new DigestDeliveryException(deliveryId, Stage.RESULT_WRITE, e);
        }
    }

    private DigestDeliveryException recordFailure(Long deliveryId, Stage stage, RuntimeException cause) {
        DigestDeliveryException failure = new DigestDeliveryException(deliveryId, stage, cause);
        try {
            deliveries.failed(deliveryId, failure.diagnostic());
            return failure;
        } catch (RuntimeException e) {
            log.warn("[다이제스트] 발송 실패 결과 기록 불가 deliveryId={}, reason={}", deliveryId, failure.diagnostic());
            DigestDeliveryException writeFailure = new DigestDeliveryException(deliveryId, Stage.RESULT_WRITE, e);
            writeFailure.addSuppressed(failure);
            return writeFailure;
        }
    }
}
