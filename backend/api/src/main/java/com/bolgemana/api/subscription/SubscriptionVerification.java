package com.bolgemana.api.subscription;

import com.bolgemana.domain.Subscriber;
import com.bolgemana.domain.SubscriberRepository;
import com.bolgemana.time.KoreanTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
class SubscriptionVerification {

    private final SubscriberRepository subscribers;

    SubscriptionVerification(SubscriberRepository subscribers) {
        this.subscribers = subscribers;
    }

    @Transactional
    public void verify(String token) {
        String tokenHash = SubscriptionTokens.hash(SubscriptionTokens.requireValid(token));
        Subscriber subscriber = subscribers.findByVerifyTokenForUpdate(tokenHash)
                .orElseThrow(() -> new SubscriptionException(SubscriptionError.INVALID_VERIFICATION_TOKEN));
        LocalDateTime now = KoreanTime.now();
        if (!subscriber.isVerificationValidAt(now)) {
            throw new SubscriptionException(SubscriptionError.EXPIRED_VERIFICATION_TOKEN);
        }
        subscriber.verify(now);
    }
}
