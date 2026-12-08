package com.bolgemana.api.subscription;

import com.bolgemana.domain.Subscriber;
import com.bolgemana.domain.SubscriberRepository;
import com.bolgemana.domain.SubscriberStatus;
import com.bolgemana.time.KoreanTime;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
class SubscriptionRegistration {

    private final SubscriberRepository subscribers;
    private final SubscriberToolSelection toolSelection;
    private final VerificationMailer mailer;
    private final SubscriptionProperties properties;
    private final TransactionTemplate transactions;

    SubscriptionRegistration(SubscriberRepository subscribers, SubscriberToolSelection toolSelection,
                             VerificationMailer mailer, SubscriptionProperties properties, TransactionTemplate transactions) {
        this.subscribers = subscribers;
        this.toolSelection = toolSelection;
        this.mailer = mailer;
        this.properties = properties;
        this.transactions = transactions;
    }

    @Transactional(propagation = Propagation.NEVER)
    public void subscribe(String email, List<Long> toolIds) {
        String normalizedEmail = email.toLowerCase(Locale.ROOT);
        String verifyToken = SubscriptionTokens.generate();
        Duration ttl = verificationTtl();

        try {
            transactions.executeWithoutResult(status -> register(normalizedEmail, toolIds, verifyToken, ttl));
        } catch (DuplicateKeyException | ConcurrencyFailureException e) {
            throw new SubscriptionException(SubscriptionError.SUBSCRIPTION_CONFLICT, e);
        }

        try {
            mailer.send(normalizedEmail, verifyToken);
        } catch (MailException e) {
            throw new SubscriptionException(SubscriptionError.VERIFICATION_EMAIL_FAILED, e);
        }
    }

    private void register(String email, List<Long> toolIds, String verifyToken, Duration ttl) {
        Optional<Subscriber> existingSubscriber = subscribers.findByEmailForUpdate(email);
        LocalDateTime issuedAt = KoreanTime.now();
        Subscriber subscriber = existingSubscriber.orElseGet(() -> Subscriber.create(email, SubscriptionTokens.generate(), issuedAt));
        if (subscriber.getStatus() == SubscriberStatus.ACTIVE) {
            throw new SubscriptionException(SubscriptionError.ALREADY_SUBSCRIBED);
        }

        Set<Long> selection = toolSelection.validate(toolIds);
        subscriber.requestVerification(SubscriptionTokens.hash(verifyToken), issuedAt.plus(ttl), issuedAt);
        subscribers.save(subscriber);
        toolSelection.replace(subscriber.getId(), selection);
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

    private Duration verificationTtl() {
        Duration ttl = properties.verificationTtl();
        if (ttl.toSeconds() <= 0) {
            throw new SubscriptionException(SubscriptionError.VERIFICATION_UNAVAILABLE);
        }
        return ttl;
    }
}
