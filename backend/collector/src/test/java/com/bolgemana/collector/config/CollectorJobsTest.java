package com.bolgemana.collector.config;

import com.bolgemana.collector.application.SummaryOutcome;
import com.bolgemana.collector.application.ToolUpdateFacade;
import com.bolgemana.collector.application.UpdateSummarizeService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class CollectorJobsTest {

    @Mock
    private ToolUpdateFacade facade;

    @Mock
    private UpdateSummarizeService summaries;

    @Nested
    class RunOnce {

        @Test
        @DisplayName("수동 요약이 실패하면 시작 명령에 실패를 전달한다")
        void failsTheCommandWhenRetryFails() {
            MockEnvironment environment = new MockEnvironment().withProperty("bolgemana.collector.retry-raw-update-id", "42");
            given(summaries.retry(42L)).willReturn(SummaryOutcome.FAILED);
            ApplicationRunner runner = new CollectorJobs(facade).collectorRunOnce(summaries, environment);

            assertThatThrownBy(() -> runner.run(new DefaultApplicationArguments()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("rawUpdateId=42", "outcome=FAILED");
            verifyNoInteractions(facade);
        }
    }
}
