package com.bolgemana.mail.digest;

import com.bolgemana.domain.SubscriberRepository;
import com.bolgemana.mail.digest.DigestDeliveries.DigestEmail;
import com.bolgemana.time.KoreanTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Optional;

@Service
class DailyDigestService {

    private static final Logger log = LoggerFactory.getLogger(DailyDigestService.class);

    private final SubscriberRepository subscribers;
    private final DigestDeliveries deliveries;
    private final DigestMail mail;

    DailyDigestService(SubscriberRepository subscribers, DigestDeliveries deliveries, DigestMail mail) {
        this.subscribers = subscribers;
        this.deliveries = deliveries;
        this.mail = mail;
    }

    public DigestSendSummary sendToday() {
        return sendFor(KoreanTime.today());
    }

    public DigestSendSummary sendFor(LocalDate date) {
        int sent = 0;
        int skipped = 0;
        int failed = 0;
        for (Long subscriberId : subscribers.findDigestRecipientIds(date)) {
            try {
                Optional<DigestEmail> email = deliveries.reserve(subscriberId, date)
                        .flatMap(deliveryId -> deliveries.startSending(subscriberId, deliveryId));
                if (email.isEmpty()) {
                    skipped++;
                    continue;
                }
                sendEmail(email.orElseThrow(), date);
                sent++;
            } catch (RuntimeException e) {
                failed++;
                log.warn("[다이제스트] 구독자 발송 처리 실패 subscriberId={}, date={}, reason={}",
                        subscriberId, date, e.getClass().getSimpleName());
            }
        }
        return new DigestSendSummary(sent, skipped, failed);
    }

    private void sendEmail(DigestEmail email, LocalDate date) {
        try {
            mail.send(date, email.recipient(), email.manageToken(), email.content().toolUpdates());
        } catch (RuntimeException e) {
            deliveries.failed(email.deliveryId(), e.getClass().getSimpleName());
            throw e;
        }
        deliveries.sent(email.deliveryId());
    }
}
