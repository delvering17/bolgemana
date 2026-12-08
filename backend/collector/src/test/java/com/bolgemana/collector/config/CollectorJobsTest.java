package com.bolgemana.collector.config;

import com.bolgemana.collector.application.SummaryOutcome;
import com.bolgemana.collector.application.ToolUpdateCollectService;
import com.bolgemana.collector.application.ToolUpdateCollectService.CollectionRun;
import com.bolgemana.collector.application.ToolUpdateFacade;
import com.bolgemana.collector.application.ToolUpdateFacade.UpdateRun;
import com.bolgemana.collector.application.UpdateSummarizeService;
import com.bolgemana.collector.application.UpdateSummarizeService.SummaryRun;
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

    @Mock
    private ToolUpdateCollectService collector;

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

        @Test
        @DisplayName("전체 파이프라인 실행에서 수집이 실패하면 명령에 실패 건수를 반환한다")
        void failsRunOnceWhenSourceFails() {
            given(facade.run()).willReturn(new UpdateRun(new CollectionRun(3, 1), new SummaryRun(0, 0, 0)));
            ApplicationRunner runner = new CollectorJobs(facade).collectorRunOnce(summaries, new MockEnvironment());

            assertThatThrownBy(() -> runner.run(new DefaultApplicationArguments()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("sourceCount=3", "failedCount=1");
        }

        @Test
        @DisplayName("수집에 성공해도 요약이 실패하면 수동 실행 실패를 전달한다")
        void failsRunOnceWhenSummaryFails() {
            given(facade.run()).willReturn(new UpdateRun(new CollectionRun(1, 0), new SummaryRun(0, 0, 1)));
            ApplicationRunner runner = new CollectorJobs(facade).collectorRunOnce(summaries, new MockEnvironment());

            assertThatThrownBy(() -> runner.run(new DefaultApplicationArguments()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("CollectionRun[sourceCount=1, failedCount=0]",
                            "SummaryRun[completedCount=0, skippedCount=0, failedCount=1]");
        }

        @Test
        @DisplayName("수집 전용 실행도 전체 수집 실패를 전달한다")
        void failsCollectOnlyWhenAllSourcesFail() {
            given(collector.collect()).willReturn(new CollectionRun(1, 1));
            ApplicationRunner runner = new CollectorJobs(facade).collectOnly(collector);

            assertThatThrownBy(() -> runner.run(new DefaultApplicationArguments()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("sourceCount=1", "failedCount=1");
        }
    }
}
