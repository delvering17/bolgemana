package com.bolgemana.domain;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "subscribers")
public class Subscriber {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String email;

    @Enumerated(EnumType.STRING)
    private SubscriberStatus status;

    @Column(length = 64)
    private String verifyToken;

    private LocalDateTime verifyTokenExpiresAt;

    @Column(nullable = false, length = 64)
    private String manageToken;

    private LocalDateTime verifiedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    protected Subscriber() {
    }

    public static Subscriber create(String email, String manageToken, LocalDateTime now) {
        var subscriber = new Subscriber();
        subscriber.email = email;
        subscriber.manageToken = manageToken;
        subscriber.status = SubscriberStatus.PENDING;
        subscriber.createdAt = now;
        subscriber.updatedAt = now;
        return subscriber;
    }

    public void requestVerification(String tokenHash, LocalDateTime expiresAt, LocalDateTime now) {
        status = SubscriberStatus.PENDING;
        verifyToken = tokenHash;
        verifyTokenExpiresAt = expiresAt;
        verifiedAt = null;
        updatedAt = now;
    }

    public boolean isVerificationValidAt(LocalDateTime now) {
        return status == SubscriberStatus.PENDING
                && verifyTokenExpiresAt != null && now.isBefore(verifyTokenExpiresAt);
    }

    public void verify(LocalDateTime now) {
        status = SubscriberStatus.ACTIVE;
        verifiedAt = now;
        updatedAt = now;
        clearVerificationToken();
    }

    public void unsubscribe(LocalDateTime now) {
        status = SubscriberStatus.UNSUBSCRIBED;
        updatedAt = now;
        clearVerificationToken();
    }

    private void clearVerificationToken() {
        verifyToken = null;
        verifyTokenExpiresAt = null;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public SubscriberStatus getStatus() {
        return status;
    }

    public String getManageToken() {
        return manageToken;
    }
}
