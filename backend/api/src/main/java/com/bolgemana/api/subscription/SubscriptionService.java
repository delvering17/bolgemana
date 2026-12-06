package com.bolgemana.api.subscription;

import com.bolgemana.domain.Subscriber;
import com.bolgemana.domain.SubscriberRepository;
import com.bolgemana.domain.SubscriberStatus;
import com.bolgemana.domain.SubscriberTool;
import com.bolgemana.domain.SubscriberToolRepository;
import com.bolgemana.domain.ToolRepository;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
class SubscriptionService {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SubscriberRepository subscribers;
    private final SubscriberToolRepository subscriberTools;
    private final ToolRepository tools;
    private final VerificationMailer mailer;
    private final SubscriptionProperties properties;
    private final TransactionTemplate transactions;
    private final Clock clock;

    SubscriptionService(SubscriberRepository subscribers, SubscriberToolRepository subscriberTools, ToolRepository tools,
                        VerificationMailer mailer, SubscriptionProperties properties,
                        TransactionTemplate transactions, Clock clock) {
        this.subscribers = subscribers;
        this.subscriberTools = subscriberTools;
        this.tools = tools;
        this.mailer = mailer;
        this.properties = properties;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.NEVER)
    public void subscribe(String email, List<Long> toolIds) {
        String normalizedEmail = email.toLowerCase(Locale.ROOT);
        String verifyToken = randomToken();
        Duration ttl = verificationTtl();

        try {
            transactions.executeWithoutResult(status -> register(normalizedEmail, Set.copyOf(toolIds), verifyToken, ttl));
        } catch (DuplicateKeyException | ConcurrencyFailureException e) {
            throw new SubscriptionException(HttpStatus.CONFLICT, "SUBSCRIPTION_CONFLICT",
                    "구독 신청이 동시에 처리됐어요. 다시 시도해 주세요.", e);
        }

        try {
            mailer.send(normalizedEmail, verifyToken);
        } catch (MailException e) {
            throw new SubscriptionException(HttpStatus.SERVICE_UNAVAILABLE, "VERIFICATION_EMAIL_FAILED",
                    "인증 메일을 보내지 못했어요. 다시 구독을 신청해 주세요.", e);
        }
    }

    private void register(String email, Set<Long> toolIds, String verifyToken, Duration ttl) {
        var now = now();
        var subscriber = subscribers.findByEmailForUpdate(email)
                .orElseGet(() -> Subscriber.create(email, randomToken(), now));
        if (subscriber.getStatus() == SubscriberStatus.ACTIVE) {
            throw new SubscriptionException(HttpStatus.CONFLICT, "ALREADY_SUBSCRIBED", "이미 구독 중인 이메일이에요.");
        }

        validateTools(toolIds);
        subscriber.requestVerification(hash(verifyToken), now.plus(ttl), now);
        subscribers.save(subscriber);
        replaceSelection(subscriber.getId(), toolIds);
    }

    @Transactional
    public void verify(String token) {
        var subscriber = subscribers.findByVerifyTokenForUpdate(hash(requireToken(token))).orElseThrow(() ->
                new SubscriptionException(HttpStatus.BAD_REQUEST, "INVALID_VERIFICATION_TOKEN",
                        "유효하지 않거나 이미 사용한 인증 링크예요."));
        var now = now();
        if (!subscriber.isVerificationValidAt(now)) {
            throw new SubscriptionException(HttpStatus.GONE, "EXPIRED_VERIFICATION_TOKEN",
                    "인증 링크가 만료됐어요. 다시 구독을 신청해 주세요.");
        }
        subscriber.verify(now);
    }

    @Transactional(readOnly = true)
    public SubscriptionSettings findSettings(String token) {
        var subscriber = subscribers.findByManageToken(requireToken(token))
                .orElseThrow(SubscriptionService::invalidManageToken);
        var toolIds = subscriberTools.findAllByIdSubscriberIdOrderByIdToolId(subscriber.getId()).stream()
                .map(SubscriberTool::getToolId)
                .toList();
        return new SubscriptionSettings(subscriber.getEmail(), subscriber.getStatus(), toolIds);
    }

    @Transactional
    public void changeSelection(String token, List<Long> toolIds) {
        var subscriber = findForManagement(token);
        if (subscriber.getStatus() == SubscriberStatus.UNSUBSCRIBED) {
            throw new SubscriptionException(HttpStatus.CONFLICT, "SUBSCRIPTION_INACTIVE",
                    "수신거부한 주소예요. 다시 구독을 신청해 주세요.");
        }

        var selection = Set.copyOf(toolIds);
        validateTools(selection);
        replaceSelection(subscriber.getId(), selection);
    }

    @Transactional
    public void unsubscribe(String token) {
        var subscriber = findForManagement(token);
        if (subscriber.getStatus() != SubscriberStatus.UNSUBSCRIBED) {
            subscriber.unsubscribe(now());
        }
    }

    private Subscriber findForManagement(String token) {
        return subscribers.findByManageTokenForUpdate(requireToken(token))
                .orElseThrow(SubscriptionService::invalidManageToken);
    }

    private void validateTools(Set<Long> requested) {
        var found = tools.findAllById(requested);
        if (requested.isEmpty() || found.size() != requested.size() || found.stream().anyMatch(tool -> !tool.isActive())) {
            throw new SubscriptionException(HttpStatus.BAD_REQUEST, "INVALID_TOOL_SELECTION",
                    "구독 가능한 툴을 한 개 이상 선택해 주세요.");
        }
    }

    private void replaceSelection(Long subscriberId, Set<Long> toolIds) {
        subscriberTools.deleteSelection(subscriberId);
        var selection = toolIds.stream().sorted().map(id -> new SubscriberTool(subscriberId, id)).toList();
        subscriberTools.saveAll(selection);
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), KST).truncatedTo(ChronoUnit.SECONDS);
    }

    private Duration verificationTtl() {
        var ttl = properties.verificationTtl();
        if (ttl == null || ttl.toSeconds() <= 0) {
            throw new SubscriptionException(HttpStatus.SERVICE_UNAVAILABLE, "VERIFICATION_UNAVAILABLE",
                    "지금은 인증 메일을 발급할 수 없어요.");
        }
        return ttl;
    }

    private static String requireToken(String token) {
        if (token.isBlank() || token.length() > 64) {
            throw new SubscriptionException(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", "링크의 토큰이 올바르지 않아요.");
        }
        return token;
    }

    private static SubscriptionException invalidManageToken() {
        return new SubscriptionException(HttpStatus.NOT_FOUND, "INVALID_MANAGE_TOKEN", "유효하지 않은 구독 관리 링크예요.");
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String token) {
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm is unavailable", e);
        }
    }

    record SubscriptionSettings(String email, SubscriberStatus status, List<Long> toolIds) {
    }
}
