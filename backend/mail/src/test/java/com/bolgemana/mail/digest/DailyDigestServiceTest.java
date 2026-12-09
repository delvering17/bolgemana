package com.bolgemana.mail.digest;

import com.bolgemana.domain.*;
import com.bolgemana.mail.support.fixture.SmtpServerFixture;
import com.bolgemana.mail.support.fixture.SmtpServerFixture.Failure;
import com.bolgemana.time.DigestCalendar;
import com.bolgemana.time.KoreanTime;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.eclipse.angus.mail.util.MailConnectException;
import org.eclipse.angus.mail.util.SocketConnectException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessagePreparator;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.ConnectException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "bolgemana.digest.cron=-",
        "bolgemana.subscription.frontend-base-url=https://frontend.example.test",
        "bolgemana.subscription.sender=no-reply@example.test"
})
class DailyDigestServiceTest {

    private static final DigestCalendar MANUAL_DIGEST_CALENDAR = new DigestCalendar("-");
    private static final LocalDate DIGEST_DATE = LocalDate.of(2026, 12, 2);
    private static final LocalDateTime KST_MIDNIGHT = DIGEST_DATE.atStartOfDay();

    @Autowired
    private DailyDigestService digest;

    @Autowired
    private DigestDeliveries digestDeliveries;

    @Autowired
    private DailyMailDeliveryRepository deliveries;

    @Autowired
    private SubscriberRepository subscribers;

    @Autowired
    private SubscriberToolRepository selections;

    @Autowired
    private UpdateSummaryRepository summaries;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private RawUpdateRepository rawUpdates;

    @Autowired
    private ToolRepository tools;

    @MockitoBean(enforceOverride = true)
    private JavaMailSender smtp;

    private Tool codex;
    private Tool claude;

    @BeforeEach
    void reset() {
        deliveries.deleteAllInBatch();
        selections.deleteAllInBatch();
        subscribers.deleteAllInBatch();
        summaries.deleteAllInBatch();
        rawUpdates.deleteAllInBatch();
        tools.deleteAllInBatch();
        codex = saveTool("codex", "Codex");
        claude = saveTool("claude", "Claude");
    }

    @Nested
    class Send {

        @Test
        @DisplayName("지정한 날짜에 구독 중인 툴의 내용 있는 요약만 한 번 발송한다")
        void sendsOnlySubscribedUpdates() throws Exception {
            Subscriber active = addSubscriber("active", codex);
            selections.save(new SubscriberTool(active.getId(), claude.getId()));
            Tool gemini = saveTool("gemini", "Gemini");
            addSubscriber("empty", gemini);
            Subscriber unsubscribed = addSubscriber("unsubscribed", codex);
            unsubscribed.unsubscribe(KST_MIDNIGHT);
            subscribers.save(unsubscribed);
            var pending = Subscriber.create("pending@example.test", "pending-token", KST_MIDNIGHT);
            subscribers.save(pending);
            selections.save(new SubscriberTool(pending.getId(), codex.getId()));

            UpdateSummary update = saveUpdate(codex, "Codex 신규 기능", "- 한국어 변경 사항 <script> 테스트", KST_MIDNIGHT);
            UpdateSummary claudeUpdate = saveUpdate(claude, "Claude 변경 사항", "- 설정이 추가됐다.", KST_MIDNIGHT);
            saveUpdate(gemini, "본문 없는 요약", "", KST_MIDNIGHT);
            saveUpdate(codex, "어제 요약", "- 제외 대상", KST_MIDNIGHT.minusDays(1));

            doAnswer(invocation -> {
                assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
                assertThat(deliveries.findBySubscriberIdAndDigestDate(active.getId(), DIGEST_DATE))
                        .hasValueSatisfying(delivery -> assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.PENDING));
                return null;
            }).when(smtp).send(any(MimeMessagePreparator.class));

            LocalDateTime beforeSend = KoreanTime.now();
            assertThat(digest.sendFor(DIGEST_DATE)).isEqualTo(new DigestSendSummary(1, 0, 0, List.of()));
            LocalDateTime afterSend = KoreanTime.now();
            assertThat(digest.sendFor(DIGEST_DATE)).isEqualTo(new DigestSendSummary(0, 1, 0, List.of()));

            var preparator = ArgumentCaptor.forClass(MimeMessagePreparator.class);
            verify(smtp).send(preparator.capture());
            var message = new MimeMessage(Session.getInstance(new Properties()));
            preparator.getValue().prepare(message);
            assertThat(message.getAllRecipients()).hasSize(1);
            assertThat(message.getAllRecipients()[0].toString()).isEqualTo("active@example.test");
            assertThat(message.getContent().toString())
                    .contains("Codex 신규 기능", "Claude 변경 사항", "&lt;script&gt;", "https://frontend.example.test/manage?token=active-token",
                            "https://frontend.example.test/unsubscribe?token=active-token")
                    .doesNotContain("본문 없는 요약", "어제 요약", "<script>");

            assertThat(deliveries.findAll())
                    .allSatisfy(delivery -> assertThat(delivery.getSentAt()).isBetween(beforeSend, afterSend))
                    .extracting(DailyMailDelivery::getSubscriberId, DailyMailDelivery::getDigestDate,
                            DailyMailDelivery::getStatus, DailyMailDelivery::getSummaryIds)
                    .containsExactly(tuple(active.getId(), DIGEST_DATE, DeliveryStatus.SENT,
                            List.of(update.getId(), claudeUpdate.getId())));
        }

        @Test
        @DisplayName("09:10부터 완료된 요약은 다음 날 뉴스레터에 한 번만 포함한다")
        void sendsLateSummariesInTheNextIssue() {
            Subscriber subscriber = addSubscriber("cutoff", codex);
            LocalDateTime cutoff = DIGEST_DATE.atTime(9, 10);
            UpdateSummary beforeCutoff = saveUpdate(codex, "당일 요약", "- 당일 변경 사항", cutoff.minusSeconds(1));
            UpdateSummary atCutoff = saveUpdate(codex, "마감 시각 요약", "- 마감 시각 변경 사항", cutoff);
            UpdateSummary afterCutoff = saveUpdate(codex, "마감 후 요약", "- 마감 후 변경 사항", cutoff.plusSeconds(1));

            assertThat(digest.sendFor(DIGEST_DATE)).isEqualTo(new DigestSendSummary(1, 0, 0, List.of()));
            assertThat(digest.sendFor(DIGEST_DATE.plusDays(1))).isEqualTo(new DigestSendSummary(1, 0, 0, List.of()));
            assertThat(digest.sendFor(DIGEST_DATE.plusDays(1))).isEqualTo(new DigestSendSummary(0, 1, 0, List.of()));

            assertThat(deliveries.findAll())
                    .extracting(DailyMailDelivery::getSubscriberId, DailyMailDelivery::getDigestDate, DailyMailDelivery::getSummaryIds)
                    .containsExactlyInAnyOrder(
                            tuple(subscriber.getId(), DIGEST_DATE, List.of(beforeCutoff.getId())),
                            tuple(subscriber.getId(), DIGEST_DATE.plusDays(1), List.of(atCutoff.getId(), afterCutoff.getId())));
            verify(smtp, times(2)).send(any(MimeMessagePreparator.class));
        }

        @Test
        @DisplayName("마감 직전 당일분으로 저장한 요약이 커밋된 뒤 구독자를 조회한다")
        void waitsForAnUncommittedSummaryBeforeFindingRecipients() throws Exception {
            addSubscriber("cutoff-transaction", codex);
            CountDownLatch summarySaved = new CountDownLatch(1);
            CountDownLatch allowCommit = new CountDownLatch(1);
            CountDownLatch sendStarted = new CountDownLatch(1);

            try (ExecutorService workers = Executors.newFixedThreadPool(2)) {
                Future<?> publisher = workers.submit(() -> transactions.executeWithoutResult(status -> {
                    summaries.lockIssueAssignment();
                    saveUpdate(codex, "발송 직전 요약", "- 신규 기능", DIGEST_DATE.atTime(9, 9, 59));
                    summarySaved.countDown();
                    try {
                        assertThat(allowCommit.await(5, TimeUnit.SECONDS)).isTrue();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new AssertionError(e);
                    }
                }));
                Future<DigestSendSummary> sender;
                try {
                    assertThat(summarySaved.await(5, TimeUnit.SECONDS)).isTrue();
                    sender = workers.submit(() -> {
                        sendStarted.countDown();
                        return digest.sendFor(DIGEST_DATE);
                    });
                    assertThat(sendStarted.await(5, TimeUnit.SECONDS)).isTrue();
                    assertThatThrownBy(() -> sender.get(250, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
                } finally {
                    allowCommit.countDown();
                }
                publisher.get(5, TimeUnit.SECONDS);
                assertThat(sender.get(5, TimeUnit.SECONDS)).isEqualTo(new DigestSendSummary(1, 0, 0, List.of()));
            }
            verify(smtp).send(any(MimeMessagePreparator.class));
        }

        @Test
        @DisplayName("SMTP 인증이 실패한 구독자만 다시 시도한다")
        void retriesOnlyFailedDelivery() {
            Subscriber first = addSubscriber("first", codex);
            Subscriber second = addSubscriber("second", codex);
            saveUpdate(codex, "신규 기능", "- 변경 사항", KST_MIDNIGHT);
            doThrow(new MailAuthenticationException("SMTP authentication failed")).doNothing().when(smtp)
                    .send(any(MimeMessagePreparator.class));

            assertThat(digest.sendFor(DIGEST_DATE)).isEqualTo(new DigestSendSummary(1, 0, 1, List.of()));
            assertThat(deliveries.findBySubscriberIdAndDigestDate(first.getId(), DIGEST_DATE)).get()
                    .extracting(DailyMailDelivery::getStatus, DailyMailDelivery::getLastError)
                    .containsExactly(DeliveryStatus.FAILED, "DIGEST_SMTP_AUTHENTICATION_FAILED (MailAuthenticationException)");

            assertThat(digest.sendFor(DIGEST_DATE)).isEqualTo(new DigestSendSummary(1, 1, 0, List.of()));
            assertThat(deliveries.findAll())
                    .extracting(DailyMailDelivery::getSubscriberId, DailyMailDelivery::getStatus,
                            DailyMailDelivery::getRetryCount, DailyMailDelivery::getLastError)
                    .containsExactlyInAnyOrder(tuple(first.getId(), DeliveryStatus.SENT, 1, null),
                            tuple(second.getId(), DeliveryStatus.SENT, 0, null));
            verify(smtp, times(3)).send(any(MimeMessagePreparator.class));
        }

        @Test
        @DisplayName("SMTP 연결 거부는 재시도 가능한 실패로 저장한다")
        void retriesConnectionFailure() {
            Subscriber subscriber = addSubscriber("connection", codex);
            saveUpdate(codex, "신규 기능", "- 변경 사항", KST_MIDNIGHT);
            SocketConnectException socketError = new SocketConnectException("Connection refused",
                    new ConnectException("Connection refused"), "smtp.example.test", 25, 5000);
            MailConnectException cause = new MailConnectException(socketError);
            doThrow(new MailSendException("Connection failed", cause, Map.of(new Object(), cause)))
                    .doNothing().when(smtp).send(any(MimeMessagePreparator.class));

            assertThat(digest.sendFor(DIGEST_DATE)).isEqualTo(new DigestSendSummary(0, 0, 1, List.of()));
            assertThat(deliveries.findBySubscriberIdAndDigestDate(subscriber.getId(), DIGEST_DATE)).get()
                    .extracting(DailyMailDelivery::getStatus, DailyMailDelivery::getLastError)
                    .containsExactly(DeliveryStatus.FAILED, "DIGEST_SMTP_CONNECTION_FAILED (MailSendException)");
            assertThat(digest.sendFor(DIGEST_DATE)).isEqualTo(new DigestSendSummary(1, 0, 0, List.of()));
            verify(smtp, times(2)).send(any(MimeMessagePreparator.class));
        }

        @ParameterizedTest
        @CsvSource({
                "GREETING, DIGEST_SMTP_CONNECTION_FAILED",
                "RECIPIENT, DIGEST_SMTP_REJECTED",
                "DATA_REJECTED, DIGEST_SMTP_REJECTED"
        })
        @DisplayName("SMTP 서버가 메시지를 받지 않았음이 명확하면 실패로 기록하고 다시 시도한다")
        void retriesRejectedSubmission(Failure failure, String errorCode) throws Exception {
            Subscriber subscriber = addSubscriber("rejected", codex);
            saveUpdate(codex, "신규 기능", "- 변경 사항", KST_MIDNIGHT);

            try (SmtpServerFixture server = new SmtpServerFixture(failure)) {
                submitFirstMessageTo(server);
                assertThat(digest.sendFor(DIGEST_DATE)).isEqualTo(new DigestSendSummary(0, 0, 1, List.of()));
                server.awaitExchange();
            }

            assertThat(deliveries.findBySubscriberIdAndDigestDate(subscriber.getId(), DIGEST_DATE)).get()
                    .extracting(DailyMailDelivery::getStatus, DailyMailDelivery::getLastError)
                    .containsExactly(DeliveryStatus.FAILED, errorCode + " (MailSendException)");
            assertThat(digest.sendFor(DIGEST_DATE)).isEqualTo(new DigestSendSummary(1, 0, 0, List.of()));
            verify(smtp, times(2)).send(any(MimeMessagePreparator.class));
        }

        @ParameterizedTest
        @EnumSource(value = Failure.class, names = {"DATA_REPLY_LOST", "QUIT_TIMEOUT"})
        @DisplayName("SMTP 수락 여부가 불명확하면 발송 이력을 유지하고 재발송하지 않는다")
        void keepsUnconfirmedDeliveryWhenSmtpThrows(Failure failure) throws Exception {
            Subscriber first = addSubscriber("first", codex);
            addSubscriber("second", codex);
            saveUpdate(codex, "신규 기능", "- 변경 사항", KST_MIDNIGHT);

            DigestSendSummary result;
            try (SmtpServerFixture server = new SmtpServerFixture(failure)) {
                submitFirstMessageTo(server);
                result = digest.sendFor(DIGEST_DATE);
                server.awaitExchange();
            }
            DailyMailDelivery delivery = deliveries.findBySubscriberIdAndDigestDate(first.getId(), DIGEST_DATE).orElseThrow();
            assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.PENDING);
            assertThat(result).isEqualTo(new DigestSendSummary(1, 0, 0, List.of(delivery.getId())));
            assertThat(digest.sendFor(DIGEST_DATE))
                    .isEqualTo(new DigestSendSummary(0, 1, 0, List.of(delivery.getId())));
            verify(smtp, times(2)).send(any(MimeMessagePreparator.class));
        }

        @Test
        @DisplayName("메일을 준비하지 못하면 SMTP 전송 실패와 다른 단계로 기록한다")
        void recordsMailPreparationFailure() {
            Subscriber subscriber = addSubscriber("preparation", codex);
            saveUpdate(codex, "신규 기능", "- 변경 사항", KST_MIDNIGHT);
            doThrow(new MailPreparationException("메시지 준비 실패")).when(smtp).send(any(MimeMessagePreparator.class));

            assertThat(digest.sendFor(DIGEST_DATE)).isEqualTo(new DigestSendSummary(0, 0, 1, List.of()));
            assertThat(deliveries.findBySubscriberIdAndDigestDate(subscriber.getId(), DIGEST_DATE)).get()
                    .extracting(DailyMailDelivery::getStatus, DailyMailDelivery::getLastError)
                    .containsExactly(DeliveryStatus.FAILED, "DIGEST_MESSAGE_PREPARATION_FAILED (MailPreparationException)");
        }

        @Test
        @DisplayName("SMTP 호출 결과가 없는 이력은 확인 전까지 재발송하지 않는다")
        void skipsPendingAttempt() {
            Subscriber subscriber = addSubscriber("claimed", codex);
            UpdateSummary update = saveUpdate(codex, "신규 기능", "- 변경 사항", KST_MIDNIGHT);
            DailyMailDelivery delivery = DailyMailDelivery.reserve(subscriber.getId(), DIGEST_DATE,
                    List.of(update.getId()), KST_MIDNIGHT);
            delivery.startSending(List.of(update.getId()));
            Long deliveryId = deliveries.save(delivery).getId();

            assertThat(digest.sendFor(DIGEST_DATE))
                    .isEqualTo(new DigestSendSummary(0, 0, 0, List.of(deliveryId)));
            subscriber.unsubscribe(KST_MIDNIGHT);
            subscribers.save(subscriber);

            assertThat(digest.sendFor(DIGEST_DATE))
                    .isEqualTo(new DigestSendSummary(0, 0, 0, List.of(deliveryId)));
            org.mockito.Mockito.verifyNoInteractions(smtp);
        }

        @Test
        @DisplayName("SMTP 호출 전에 중단된 예약은 안전하게 이어서 발송한다")
        void resumesReservation() {
            Subscriber subscriber = addSubscriber("reserved", codex);
            saveUpdate(codex, "신규 기능", "- 변경 사항", KST_MIDNIGHT);
            digestDeliveries.reserve(subscriber.getId(), DIGEST_DATE).orElseThrow();

            assertThat(digest.sendFor(DIGEST_DATE)).isEqualTo(new DigestSendSummary(1, 0, 0, List.of()));
            verify(smtp).send(any(MimeMessagePreparator.class));
        }

        @Test
        @DisplayName("예약 후 수신거부한 구독자는 SMTP 발송을 시작하지 않는다")
        void skipsSubscriberWhoUnsubscribedAfterReservation() {
            Subscriber subscriber = addSubscriber("unsubscribe-after-reservation", codex);
            saveUpdate(codex, "신규 기능", "- 변경 사항", KST_MIDNIGHT);
            Long deliveryId = digestDeliveries.reserve(subscriber.getId(), DIGEST_DATE).orElseThrow().deliveryId();

            subscriber.unsubscribe(KST_MIDNIGHT);
            subscribers.save(subscriber);

            assertThat(digestDeliveries.startSending(subscriber.getId(), deliveryId)).isEmpty();
            assertThat(deliveries.findById(deliveryId)).get()
                    .extracting(DailyMailDelivery::getStatus).isEqualTo(DeliveryStatus.RESERVED);
        }

        @Test
        @DisplayName("예약 후 바뀐 도구 선택으로 발송 본문과 요약 ID를 확정한다")
        void refreshesSelectionBeforeSending() {
            Subscriber subscriber = addSubscriber("changed-selection", codex);
            saveUpdate(codex, "Codex 기능", "- Codex 변경 사항", KST_MIDNIGHT);
            UpdateSummary newSelection = saveUpdate(claude, "Claude 기능", "- Claude 변경 사항", KST_MIDNIGHT);
            Long deliveryId = digestDeliveries.reserve(subscriber.getId(), DIGEST_DATE).orElseThrow().deliveryId();

            selections.deleteAllInBatch();
            selections.save(new SubscriberTool(subscriber.getId(), claude.getId()));

            DigestDeliveries.DigestEmail email = digestDeliveries.startSending(subscriber.getId(), deliveryId).orElseThrow();
            assertThat(email.content().toolUpdates()).extracting(DigestToolUpdates::toolName).containsExactly("Claude");
            assertThat(email.content().summaryIds()).containsExactly(newSelection.getId());
            assertThat(deliveries.findById(deliveryId)).hasValueSatisfying(delivery ->
                    assertThat(delivery.getSummaryIds()).containsExactly(newSelection.getId()));
        }

        @Test
        @DisplayName("SMTP 수락 여부를 확인한 건은 미수락으로 판정된 경우에만 다시 발송한다")
        void retriesOnlyAfterConfirmedNonDelivery() {
            Subscriber delivered = addSubscriber("delivered", codex);
            Subscriber notDelivered = addSubscriber("not-delivered", codex);
            saveUpdate(codex, "신규 기능", "- 변경 사항", KST_MIDNIGHT);
            Long accepted = digestDeliveries.reserve(delivered.getId(), DIGEST_DATE).orElseThrow().deliveryId();
            Long rejected = digestDeliveries.reserve(notDelivered.getId(), DIGEST_DATE).orElseThrow().deliveryId();
            assertThat(digestDeliveries.startSending(delivered.getId(), accepted)).isPresent();
            assertThat(digestDeliveries.startSending(notDelivered.getId(), rejected)).isPresent();
            assertThat(digestDeliveries.startSending(notDelivered.getId(), rejected)).isEmpty();

            digestDeliveries.reconcile(accepted, true);
            digestDeliveries.reconcile(rejected, false);
            assertThatThrownBy(() -> digestDeliveries.reconcile(accepted, false))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("deliveryId=" + accepted, "currentStatus=SENT", "expectedStatus=PENDING");

            assertThat(digest.sendFor(DIGEST_DATE)).isEqualTo(new DigestSendSummary(1, 1, 0, List.of()));
            verify(smtp).send(any(MimeMessagePreparator.class));
        }
    }

    private void submitFirstMessageTo(SmtpServerFixture server) {
        JavaMailSenderImpl sender = server.mailSender();
        doAnswer(invocation -> {
            MimeMessagePreparator message = invocation.getArgument(0);
            sender.send(message);
            return null;
        }).doNothing().when(smtp).send(any(MimeMessagePreparator.class));
    }

    private Tool saveTool(String slug, String name) {
        return tools.save(Tool.create(slug, name, SourceType.GITHUB_RELEASES, "https://example.test/releases", KST_MIDNIGHT));
    }

    private Subscriber addSubscriber(String alias, Tool tool) {
        var subscriber = Subscriber.create(alias + "@example.test", alias + "-token", KST_MIDNIGHT);
        subscriber.verify(KST_MIDNIGHT);
        subscribers.save(subscriber);
        selections.save(new SubscriberTool(subscriber.getId(), tool.getId()));
        return subscriber;
    }

    private UpdateSummary saveUpdate(Tool tool, String title, String content, LocalDateTime when) {
        RawUpdate raw = rawUpdates.save(RawUpdate.create(tool.getId(), title, "a".repeat(64), title, null, content,
                "https://example.test/releases/detail", when, when));
        return summaries.save(UpdateSummary.create(raw, title, content, when, MANUAL_DIGEST_CALENDAR.issueDate(when)));
    }
}
