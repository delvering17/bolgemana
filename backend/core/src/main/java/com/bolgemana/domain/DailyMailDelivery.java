package com.bolgemana.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "daily_mail_deliveries")
public class DailyMailDelivery {

    private static final List<DeliveryStatus> RESERVABLE_STATUSES = List.of(DeliveryStatus.RESERVED, DeliveryStatus.FAILED);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long subscriberId;
    private LocalDate digestDate;

    @Enumerated(EnumType.STRING)
    private DeliveryType deliveryType;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<Long> summaryIds;

    @Enumerated(EnumType.STRING)
    private DeliveryStatus status;

    private int retryCount;
    private String lastError;
    private LocalDateTime sentAt;
    private LocalDateTime createdAt;

    protected DailyMailDelivery() {
    }

    public static DailyMailDelivery reserve(Long subscriberId, LocalDate digestDate, List<Long> summaryIds, LocalDateTime now) {
        DailyMailDelivery delivery = new DailyMailDelivery();
        delivery.subscriberId = subscriberId;
        delivery.digestDate = digestDate;
        delivery.deliveryType = DeliveryType.DIGEST;
        delivery.status = DeliveryStatus.RESERVED;
        delivery.summaryIds = List.copyOf(summaryIds);
        delivery.createdAt = now;
        return delivery;
    }

    public void reserve(List<Long> summaryIds) {
        if (status == null || !RESERVABLE_STATUSES.contains(status)) {
            throw new IllegalStateException("다시 예약할 수 없는 발송입니다. deliveryId=%s, currentStatus=%s, allowedStatuses=%s"
                    .formatted(id, status, RESERVABLE_STATUSES));
        }
        status = DeliveryStatus.RESERVED;
        this.summaryIds = List.copyOf(summaryIds);
    }

    public boolean startSending(List<Long> currentSummaryIds) {
        if (status != DeliveryStatus.RESERVED) {
            return false;
        }
        summaryIds = List.copyOf(currentSummaryIds);
        status = DeliveryStatus.PENDING;
        return true;
    }

    public void sent(LocalDateTime now) {
        requirePending();
        status = DeliveryStatus.SENT;
        sentAt = now;
        lastError = null;
    }

    public void failed(String reason) {
        requirePending();
        status = DeliveryStatus.FAILED;
        retryCount++;
        lastError = reason;
    }

    private void requirePending() {
        if (status != DeliveryStatus.PENDING) {
            throw new IllegalStateException("SMTP 결과를 기록할 수 없는 발송입니다. deliveryId=%s, currentStatus=%s, expectedStatus=%s"
                    .formatted(id, status, DeliveryStatus.PENDING));
        }
    }

    public Long getId() {
        return id;
    }

    public Long getSubscriberId() {
        return subscriberId;
    }

    public LocalDate getDigestDate() {
        return digestDate;
    }

    public List<Long> getSummaryIds() {
        return List.copyOf(summaryIds);
    }

    public DeliveryStatus getStatus() {
        return status;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public String getLastError() {
        return lastError;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }
}
