package com.bolgemana.mail.digest;

import com.bolgemana.domain.DailyMailDelivery;
import com.bolgemana.domain.DailyMailDeliveryRepository;
import com.bolgemana.domain.DeliveryStatus;
import com.bolgemana.domain.Subscriber;
import com.bolgemana.domain.SubscriberRepository;
import com.bolgemana.domain.SubscriberStatus;
import com.bolgemana.time.KoreanTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
public class DigestDeliveries {

    private final SubscriberRepository subscribers;
    private final DailyMailDeliveryRepository deliveries;
    private final DigestContentReader contentReader;

    DigestDeliveries(SubscriberRepository subscribers, DailyMailDeliveryRepository deliveries,
                     DigestContentReader contentReader) {
        this.subscribers = subscribers;
        this.deliveries = deliveries;
        this.contentReader = contentReader;
    }

    @Transactional
    Optional<Reservation> reserve(Long subscriberId, LocalDate date) {
        if (lockActiveSubscriber(subscriberId).isEmpty()) {
            return Optional.empty();
        }

        DailyMailDelivery delivery = deliveries.findBySubscriberIdAndDigestDate(subscriberId, date).orElse(null);
        if (delivery != null && delivery.getStatus() == DeliveryStatus.PENDING) {
            return Optional.of(new Reservation(delivery.getId(), true));
        }
        if (delivery != null && delivery.getStatus() == DeliveryStatus.SENT) {
            return Optional.empty();
        }

        DigestContent content = contentReader.read(subscriberId, date);
        if (content.isEmpty()) {
            return Optional.empty();
        }
        if (delivery == null) {
            delivery = deliveries.save(DailyMailDelivery.reserve(subscriberId, date, content.summaryIds(), KoreanTime.now()));
        } else {
            delivery.reserve(content.summaryIds());
        }
        return Optional.of(new Reservation(delivery.getId(), false));
    }

    @Transactional
    Optional<DigestEmail> startSending(Long subscriberId, Long deliveryId) {
        Subscriber subscriber = lockActiveSubscriber(subscriberId).orElse(null);
        if (subscriber == null) {
            return Optional.empty();
        }

        DailyMailDelivery delivery = deliveries.findByIdForUpdate(deliveryId).orElseThrow();
        if (!delivery.getSubscriberId().equals(subscriberId) || delivery.getStatus() != DeliveryStatus.RESERVED) {
            return Optional.empty();
        }

        DigestContent currentContent = contentReader.read(subscriberId, delivery.getDigestDate());
        if (currentContent.isEmpty() || !delivery.startSending(currentContent.summaryIds())) {
            return Optional.empty();
        }
        return Optional.of(new DigestEmail(deliveryId, subscriber.getEmail(), subscriber.getManageToken(), currentContent));
    }

    @Transactional
    void sent(Long id) {
        deliveryForUpdate(id).sent(KoreanTime.now());
    }

    @Transactional
    void failed(Long id, String reason) {
        deliveryForUpdate(id).failed(reason);
    }

    @Transactional(readOnly = true)
    List<Long> findUnconfirmedIds(LocalDate date) {
        return deliveries.findUnconfirmedIds(date);
    }

    @Transactional
    public void reconcile(Long id, boolean delivered) {
        DailyMailDelivery delivery = deliveryForUpdate(id);
        if (delivered) {
            // SMTP 수락은 확인됐지만 정확한 수락 시각을 기록하지 못한 건이다.
            delivery.sent(null);
        } else {
            delivery.failed("SMTP에서 수락되지 않은 것으로 확인됨");
        }
    }

    private Optional<Subscriber> lockActiveSubscriber(Long subscriberId) {
        return subscribers.findByIdForUpdate(subscriberId)
                .filter(subscriber -> subscriber.getStatus() == SubscriberStatus.ACTIVE);
    }

    private DailyMailDelivery deliveryForUpdate(Long id) {
        return deliveries.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalStateException("발송 이력이 없습니다. deliveryId=" + id));
    }

    record Reservation(Long deliveryId, boolean awaitingConfirmation) {
    }

    record DigestEmail(Long deliveryId, String recipient, String manageToken, DigestContent content) {
    }
}
