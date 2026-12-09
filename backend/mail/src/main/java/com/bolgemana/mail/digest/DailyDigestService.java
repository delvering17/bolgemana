package com.bolgemana.mail.digest;

import com.bolgemana.mail.digest.DigestDeliveries.Reservation;
import com.bolgemana.mail.digest.DigestDeliveries.DigestEmail;
import com.bolgemana.mail.digest.DigestDeliveryException.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
public class DailyDigestService {

    private static final Logger log = LoggerFactory.getLogger(DailyDigestService.class);

    private final DigestContentReader contentReader;
    private final DigestDeliveries deliveries;
    private final DigestSmtpSender sender;

    DailyDigestService(DigestContentReader contentReader, DigestDeliveries deliveries, DigestSmtpSender sender) {
        this.contentReader = contentReader;
        this.deliveries = deliveries;
        this.sender = sender;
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
                sendAndRecord(emailToSend.orElseThrow(), date);
                sent++;
            } catch (DigestDeliveryException e) {
                if (!e.acceptanceUnknown()) {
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

    private void sendAndRecord(DigestEmail email, LocalDate date) {
        try {
            sender.submit(email, date);
        } catch (DigestDeliveryException failure) {
            if (!failure.acceptanceUnknown()) {
                recordFailure(failure);
            }
            throw failure;
        }

        try {
            deliveries.sent(email.deliveryId());
        } catch (RuntimeException e) {
            throw new DigestDeliveryException(email.deliveryId(), Stage.RESULT_WRITE, e);
        }
    }

    private void recordFailure(DigestDeliveryException failure) {
        Long deliveryId = failure.deliveryId();
        try {
            deliveries.failed(deliveryId, failure.diagnostic());
        } catch (RuntimeException e) {
            log.warn("[다이제스트] 발송 실패 결과 기록 불가 deliveryId={}, reason={}", deliveryId, failure.diagnostic());
            DigestDeliveryException writeFailure = new DigestDeliveryException(deliveryId, Stage.RESULT_WRITE, e);
            writeFailure.addSuppressed(failure);
            throw writeFailure;
        }
    }
}
