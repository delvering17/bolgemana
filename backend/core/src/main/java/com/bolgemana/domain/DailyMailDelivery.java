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
        delivery.reserve(summaryIds);
        delivery.createdAt = now;
        return delivery;
    }

    public void reserve(List<Long> summaryIds) {
        status = DeliveryStatus.RESERVED;
        this.summaryIds = List.copyOf(summaryIds);
    }

    public boolean startSending(List<Long> reservedSummaryIds) {
        if (status != DeliveryStatus.RESERVED || !summaryIds.equals(reservedSummaryIds)) {
            return false;
        }
        status = DeliveryStatus.PENDING;
        return true;
    }

    public void sent(LocalDateTime now) {
        status = DeliveryStatus.SENT;
        sentAt = now;
        lastError = null;
    }

    public void failed(String reason) {
        status = DeliveryStatus.FAILED;
        retryCount++;
        lastError = reason;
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
