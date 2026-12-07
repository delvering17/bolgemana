package com.bolgemana.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class SubscriberTest {

    @Test
    @DisplayName("인증 토큰은 만료 시각 직전까지 유효하다")
    void verificationExpiresAtConfiguredTime() {
        var issuedAt = LocalDateTime.of(2026, 12, 2, 0, 0);
        LocalDateTime expiresAt = issuedAt.plusHours(24);
        var subscriber = Subscriber.create("subscriber@example.test", "manage-token", issuedAt);
        subscriber.requestVerification("token-hash", expiresAt, issuedAt);

        assertThat(subscriber.isVerificationValidAt(expiresAt.minusSeconds(1))).isTrue();
        assertThat(subscriber.isVerificationValidAt(expiresAt)).isFalse();
    }
}
