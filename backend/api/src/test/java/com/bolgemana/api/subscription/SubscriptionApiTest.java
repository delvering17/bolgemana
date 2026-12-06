package com.bolgemana.api.subscription;

import com.bolgemana.domain.SourceType;
import com.bolgemana.domain.SubscriberRepository;
import com.bolgemana.domain.SubscriberToolRepository;
import com.bolgemana.domain.Tool;
import com.bolgemana.domain.ToolRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "bolgemana.subscription.verification-ttl=PT1H",
        "bolgemana.subscription.frontend-base-url=https://frontend.example.test"
})
@AutoConfigureMockMvc
class SubscriptionApiTest {

    private static final String EMAIL = "subscriber@example.test";
    private static final String MANAGE = "/api/subscriptions/manage";
    private static final String VERIFY = "/api/subscriptions/verify";
    private static final String UNSUBSCRIBE = "/api/subscriptions/unsubscribe";
    private static final LocalDateTime NOW_KST = LocalDateTime.of(2026, 12, 2, 0, 0);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ToolRepository tools;

    @Autowired
    private SubscriberRepository subscribers;

    @Autowired
    private SubscriberToolRepository subscriberTools;

    @MockitoBean(enforceOverride = true)
    private VerificationMailer mailer;

    @TestBean(methodName = "fixedClock", enforceOverride = true)
    private Clock subscriptionClock;

    private Long codex;
    private Long claude;
    private Long inactive;

    static Clock fixedClock() {
        return Clock.fixed(Instant.parse("2026-12-01T15:00:00Z"), ZoneOffset.UTC);
    }

    @BeforeEach
    void setUp() {
        subscriberTools.deleteAllInBatch();
        subscribers.deleteAllInBatch();
        tools.deleteAllInBatch();
        codex = saveTool("codex", "Codex", true);
        claude = saveTool("claude-code", "Claude Code", true);
        inactive = saveTool("gemini-cli", "Gemini CLI", false);
    }

    @Nested
    class Subscribe {

        @Test
        @DisplayName("신청과 인증, 설정 변경, 수신거부가 DB에 차례대로 반영된다")
        void completesSubscriptionLifecycle() throws Exception {
            doAnswer(invocation -> {
                assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
                assertThat(subscriberColumn("status", String.class)).isEqualTo("PENDING");
                return null;
            }).when(mailer).send(eq(EMAIL), anyString());

            requestSubscription(EMAIL, codex).andExpect(status().isAccepted());
            String verifyToken = issuedVerificationToken();
            assertThat(subscriberColumn("verify_token", String.class)).hasSize(64).isNotEqualTo(verifyToken);
            assertThat(subscriberColumn("verify_token_expires_at", LocalDateTime.class)).isEqualTo(NOW_KST.plusHours(1));

            mvc.perform(get(VERIFY).param("token", verifyToken))
                    .andExpect(status().isOk()).andExpect(content().string(containsString("구독 인증하기")));
            assertThat(subscriberColumn("status", String.class)).isEqualTo("PENDING");

            mvc.perform(post(VERIFY).contentType(MediaType.APPLICATION_FORM_URLENCODED_VALUE)
                            .param("token", verifyToken))
                    .andExpect(status().isOk()).andExpect(content().string(containsString("구독이 완료됐어요")));
            mvc.perform(post(VERIFY).param("token", verifyToken))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_VERIFICATION_TOKEN"));
            assertThat(subscriberColumn("verify_token", String.class)).isNull();
            assertThat(subscriberColumn("verify_token_expires_at", LocalDateTime.class)).isNull();
            assertThat(subscriberColumn("verified_at", LocalDateTime.class)).isEqualTo(NOW_KST);

            requestSubscription(EMAIL, claude).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("ALREADY_SUBSCRIBED"));
            String manageToken = subscriberColumn("manage_token", String.class);
            mvc.perform(get(MANAGE).param("token", manageToken))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                    .andExpect(jsonPath("$.email").value(EMAIL))
                    .andExpect(jsonPath("$.status").value("ACTIVE"))
                    .andExpect(jsonPath("$.toolIds[0]").value(codex.intValue()));

            changeTools(manageToken, claude).andExpect(status().isNoContent());
            mvc.perform(get(MANAGE).param("token", manageToken))
                    .andExpect(jsonPath("$.toolIds.length()").value(1))
                    .andExpect(jsonPath("$.toolIds[0]").value(claude.intValue()));

            mvc.perform(post(UNSUBSCRIBE).param("token", manageToken)).andExpect(status().isNoContent());
            mvc.perform(post(UNSUBSCRIBE).param("token", manageToken)).andExpect(status().isNoContent());
            mvc.perform(get(MANAGE).param("token", manageToken))
                    .andExpect(jsonPath("$.status").value("UNSUBSCRIBED"));
            changeTools(manageToken, codex).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("SUBSCRIPTION_INACTIVE"));
        }

        @Test
        @DisplayName("재신청하면 선택과 인증 토큰이 교체되고 수신거부 후 다시 인증할 수 있다")
        void rotatesTokenAndSupportsResubscription() throws Exception {
            requestSubscription(EMAIL, codex).andExpect(status().isAccepted());
            requestSubscription(EMAIL, claude).andExpect(status().isAccepted());
            var sentTokens = ArgumentCaptor.forClass(String.class);
            verify(mailer, times(2)).send(eq(EMAIL), sentTokens.capture());
            assertThat(sentTokens.getAllValues()).doesNotHaveDuplicates();

            mvc.perform(post(VERIFY).param("token", sentTokens.getAllValues().getFirst()))
                    .andExpect(status().isBadRequest());
            mvc.perform(post(VERIFY).param("token", sentTokens.getValue())).andExpect(status().isNoContent());
            String manageToken = subscriberColumn("manage_token", String.class);
            mvc.perform(get(MANAGE).param("token", manageToken))
                    .andExpect(jsonPath("$.toolIds[0]").value(claude.intValue()));
            mvc.perform(post(UNSUBSCRIBE).param("token", manageToken)).andExpect(status().isNoContent());

            requestSubscription(EMAIL, codex).andExpect(status().isAccepted());
            verify(mailer, times(3)).send(eq(EMAIL), sentTokens.capture());
            assertThat(subscriberColumn("verified_at", LocalDateTime.class)).isNull();
            mvc.perform(post(VERIFY).param("token", sentTokens.getValue())).andExpect(status().isNoContent());
            mvc.perform(get(MANAGE).param("token", manageToken))
                    .andExpect(jsonPath("$.toolIds[0]").value(codex.intValue()))
                    .andExpect(jsonPath("$.status").value("ACTIVE"));
        }

        @Test
        @DisplayName("토큰 만료 시각에 도달하면 인증이 거부된다")
        void rejectsExpiredTokenAtBoundary() throws Exception {
            requestSubscription(EMAIL, codex).andExpect(status().isAccepted());
            jdbc.update("UPDATE subscribers SET verify_token_expires_at = ? WHERE email = ?", NOW_KST, EMAIL);

            mvc.perform(post(VERIFY).param("token", issuedVerificationToken()))
                    .andExpect(status().isGone())
                    .andExpect(jsonPath("$.code").value("EXPIRED_VERIFICATION_TOKEN"));
            assertThat(subscriberColumn("status", String.class)).isEqualTo("PENDING");
        }

        @Test
        @DisplayName("잘못된 이메일과 유효하지 않은 툴 선택은 구독을 생성하지 않는다")
        void rejectsInvalidRequests() throws Exception {
            requestSubscription("invalid", codex).andExpect(status().isBadRequest());
            requestSubscription(EMAIL).andExpect(status().isBadRequest());
            requestSubscription(EMAIL, -1L).andExpect(status().isBadRequest());
            requestSubscription(EMAIL, inactive).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_TOOL_SELECTION"));
            requestSubscription(EMAIL, Long.MAX_VALUE).andExpect(status().isBadRequest());
            assertThat(subscribers.count()).isZero();
            verifyNoInteractions(mailer);
        }

        @Test
        @DisplayName("메일 발송이 실패해도 대기 상태가 보존되고 재신청으로 회복한다")
        void preservesPendingRegistrationAfterMailFailure() throws Exception {
            doThrow(new MailSendException("SMTP unavailable")).doNothing().when(mailer).send(eq(EMAIL), anyString());

            requestSubscription(EMAIL, codex).andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.code").value("VERIFICATION_EMAIL_FAILED"));
            assertThat(subscriberColumn("status", String.class)).isEqualTo("PENDING");

            requestSubscription(EMAIL, claude).andExpect(status().isAccepted());
            assertThat(subscribers.count()).isOne();
        }
    }

    @Nested
    class SettingsAndTools {

        @Test
        @DisplayName("관리 토큰은 대소문자를 정확히 구분한다")
        void distinguishesTokenCase() throws Exception {
            requestSubscription(EMAIL, codex).andExpect(status().isAccepted());
            jdbc.update("UPDATE subscribers SET manage_token = 'Case-Sensitive' WHERE email = ?", EMAIL);

            mvc.perform(get(MANAGE).param("token", "case-sensitive")).andExpect(status().isNotFound());
            mvc.perform(get(MANAGE).param("token", "Case-Sensitive")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("활성 툴만 표시하고 설정된 프론트엔드 origin에 CORS를 허용한다")
        void listsActiveToolsAndRestrictsCors() throws Exception {
            mvc.perform(get("/api/tools").header(HttpHeaders.ORIGIN, "https://frontend.example.test"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://frontend.example.test"))
                    .andExpect(jsonPath("$.length()").value(2))
                    .andExpect(jsonPath("$[0].slug").value("codex"))
                    .andExpect(jsonPath("$[1].displayName").value("Claude Code"));

            mvc.perform(options(MANAGE)
                            .header(HttpHeaders.ORIGIN, "https://elsewhere.example.test")
                            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "PUT"))
                    .andExpect(status().isForbidden());
        }
    }

    private Long saveTool(String slug, String name, boolean active) {
        var tool = Tool.create(slug, name, SourceType.GITHUB_RELEASES, "https://example.test/releases", NOW_KST);
        if (!active) {
            tool.setInactive();
        }
        return tools.save(tool).getId();
    }

    private ResultActions requestSubscription(String email, Long... toolIds) throws Exception {
        return mvc.perform(post("/api/subscriptions").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","toolIds":%s}
                        """.formatted(email, java.util.Arrays.toString(toolIds))));
    }

    private ResultActions changeTools(String token, Long toolId) throws Exception {
        return mvc.perform(put(MANAGE).param("token", token).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"toolIds":[%d]}
                        """.formatted(toolId)));
    }

    private String issuedVerificationToken() {
        var token = ArgumentCaptor.forClass(String.class);
        verify(mailer).send(eq(EMAIL), token.capture());
        return token.getValue();
    }

    private <T> T subscriberColumn(String column, Class<T> type) {
        return jdbc.queryForObject("SELECT " + column + " FROM subscribers WHERE email = ?", type, EMAIL);
    }
}
