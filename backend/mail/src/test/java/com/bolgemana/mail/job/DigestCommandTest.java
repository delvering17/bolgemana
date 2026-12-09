package com.bolgemana.mail.job;

import com.bolgemana.mail.digest.DailyDigestService;
import com.bolgemana.mail.digest.DigestDeliveries;
import com.bolgemana.mail.digest.DigestSendSummary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.mock.env.MockEnvironment;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class DigestCommandTest {

    @Mock
    private DailyDigestService digest;

    @Mock
    private DigestDeliveries deliveries;

    @Nested
    class RunOnce {

        @Test
        @DisplayName("수동 확인 명령은 발송 날짜를 해석하지 않고 해당 이력만 갱신한다")
        void reconciliationTakesPrecedenceOverDate() throws Exception {
            MockEnvironment environment = new MockEnvironment()
                    .withProperty("bolgemana.digest.reconcile-delivery-id", "42")
                    .withProperty("bolgemana.digest.delivered", "false")
                    .withProperty("bolgemana.digest.date", "invalid-date");
            ApplicationRunner command = new DigestCommand().digestRunOnce(digest, deliveries, environment);

            command.run(new DefaultApplicationArguments());

            verify(deliveries).reconcile(42L, false);
            verifyNoInteractions(digest);
        }

        @Test
        @DisplayName("SMTP 결과 확인이 필요한 발송 ID를 수동 명령에 전달한다")
        void reportsUnconfirmedDeliveries() {
            LocalDate date = LocalDate.of(2026, 12, 2);
            Long deliveryId = 42L;
            MockEnvironment environment = new MockEnvironment().withProperty("bolgemana.digest.date", date.toString());
            given(digest.sendFor(date)).willReturn(new DigestSendSummary(0, 0, 0, List.of(deliveryId)));
            ApplicationRunner command = new DigestCommand().digestRunOnce(digest, deliveries, environment);

            assertThatThrownBy(() -> command.run(new DefaultApplicationArguments()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("failedCount=0", "unconfirmedDeliveryIds=[" + deliveryId + "]");
            verifyNoInteractions(deliveries);
        }
    }
}
