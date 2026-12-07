package com.bolgemana.api.subscription;

import com.bolgemana.domain.Subscriber;
import com.bolgemana.domain.SubscriberRepository;
import com.bolgemana.domain.SubscriberStatus;
import com.bolgemana.domain.SubscriberTool;
import com.bolgemana.domain.SubscriberToolRepository;
import com.bolgemana.domain.Tool;
import com.bolgemana.domain.ToolRepository;
import com.bolgemana.time.KoreanTime;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
class SubscriptionService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final SubscriberRepository subscribers;
    private final SubscriberToolRepository subscriberTools;
    private final ToolRepository tools;
    private final VerificationMailer mailer;
    private final SubscriptionProperties properties;
    private final TransactionTemplate transactions;

    SubscriptionService(SubscriberRepository subscribers, SubscriberToolRepository subscriberTools, ToolRepository tools,
                        VerificationMailer mailer, SubscriptionProperties properties,
                        TransactionTemplate transactions) {
        this.subscribers = subscribers;
        this.subscriberTools = subscriberTools;
        this.tools = tools;
        this.mailer = mailer;
        this.properties = properties;
        this.transactions = transactions;
    }

    @Transactional(propagation = Propagation.NEVER)
    public void subscribe(String email, List<Long> toolIds) {
        String normalizedEmail = email.toLowerCase(Locale.ROOT);
        String verifyToken = randomToken();
        Duration ttl = verificationTtl();

        try {
            transactions.executeWithoutResult(status -> register(normalizedEmail, Set.copyOf(toolIds), verifyToken, ttl));
        } catch (DuplicateKeyException | ConcurrencyFailureException e) {
            throw new SubscriptionException(SubscriptionError.SUBSCRIPTION_CONFLICT, e);
        }

        try {
            mailer.send(normalizedEmail, verifyToken);
        } catch (MailException e) {
            throw new SubscriptionException(SubscriptionError.VERIFICATION_EMAIL_FAILED, e);
        }
    }

    private void register(String email, Set<Long> toolIds, String verifyToken, Duration ttl) {
        Optional<Subscriber> existingSubscriber = subscribers.findByEmailForUpdate(email);
        LocalDateTime issuedAt = KoreanTime.now();
        Subscriber subscriber = existingSubscriber.orElseGet(() -> Subscriber.create(email, randomToken(), issuedAt));
        if (subscriber.getStatus() == SubscriberStatus.ACTIVE) {
            throw new SubscriptionException(SubscriptionError.ALREADY_SUBSCRIBED);
        }

        validateTools(toolIds);
        subscriber.requestVerification(hash(verifyToken), issuedAt.plus(ttl), issuedAt);
        subscribers.save(subscriber);
        replaceToolSelection(subscriber.getId(), toolIds);
    }

    @Transactional
    public void verify(String token) {
        Subscriber subscriber = subscribers.findByVerifyTokenForUpdate(hash(requireToken(token)))
                .orElseThrow(() -> new SubscriptionException(SubscriptionError.INVALID_VERIFICATION_TOKEN));
        LocalDateTime now = KoreanTime.now();
        if (!subscriber.isVerificationValidAt(now)) {
            throw new SubscriptionException(SubscriptionError.EXPIRED_VERIFICATION_TOKEN);
        }
        subscriber.verify(now);
    }

    @Transactional(readOnly = true)
    public SubscriptionSettings findSettings(String token) {
        Subscriber subscriber = subscribers.findByManageToken(requireToken(token))
                .orElseThrow(SubscriptionService::invalidManageToken);
        List<Long> toolIds = subscriberTools.findAllByIdSubscriberIdOrderByIdToolId(subscriber.getId()).stream()
                .map(SubscriberTool::getToolId)
                .toList();
        return new SubscriptionSettings(subscriber.getEmail(), subscriber.getStatus(), toolIds);
    }

    @Transactional
    public void changeSelection(String token, List<Long> toolIds) {
        Subscriber subscriber = findSubscriberForManagement(token);
        if (subscriber.getStatus() == SubscriberStatus.UNSUBSCRIBED) {
            throw new SubscriptionException(SubscriptionError.SUBSCRIPTION_INACTIVE);
        }

        Set<Long> selection = Set.copyOf(toolIds);
        validateTools(selection);
        replaceToolSelection(subscriber.getId(), selection);
    }

    @Transactional
    public void unsubscribe(String token) {
        Subscriber subscriber = findSubscriberForManagement(token);
        if (subscriber.getStatus() != SubscriberStatus.UNSUBSCRIBED) {
            subscriber.unsubscribe(KoreanTime.now());
        }
    }

    private Subscriber findSubscriberForManagement(String token) {
        return subscribers.findByManageTokenForUpdate(requireToken(token))
                .orElseThrow(SubscriptionService::invalidManageToken);
    }

    private void validateTools(Set<Long> requested) {
        List<Tool> found = tools.findAllById(requested);
        if (requested.isEmpty() || found.size() != requested.size() || found.stream().anyMatch(tool -> !tool.isActive())) {
            throw new SubscriptionException(SubscriptionError.INVALID_TOOL_SELECTION);
        }
    }

    private void replaceToolSelection(Long subscriberId, Set<Long> toolIds) {
        subscriberTools.deleteSelection(subscriberId);
        List<SubscriberTool> selection = toolIds.stream().sorted().map(id -> new SubscriberTool(subscriberId, id)).toList();
        subscriberTools.saveAll(selection);
    }

    private Duration verificationTtl() {
        Duration ttl = properties.verificationTtl();
        if (ttl.toSeconds() <= 0) {
            throw new SubscriptionException(SubscriptionError.VERIFICATION_UNAVAILABLE);
        }
        return ttl;
    }

    private static String requireToken(String token) {
        if (token.isBlank() || token.length() > 64) {
            throw new SubscriptionException(SubscriptionError.INVALID_TOKEN);
        }
        return token;
    }

    private static SubscriptionException invalidManageToken() {
        return new SubscriptionException(SubscriptionError.INVALID_MANAGE_TOKEN);
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm is unavailable", e);
        }
    }

    record SubscriptionSettings(String email, SubscriberStatus status, List<Long> toolIds) {
    }
}
