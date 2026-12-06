package com.bolgemana.collector.application;

import com.bolgemana.collector.application.summarizer.UpdateSummarizer;
import com.bolgemana.collector.application.summarizer.dto.SummarizeResult;
import com.bolgemana.collector.support.error.SummarizeException;
import com.bolgemana.collector.support.fixture.GithubReleaseResponseFixture;
import com.bolgemana.collector.support.fixture.ToolFixture;
import com.bolgemana.domain.RawUpdate;
import com.bolgemana.domain.RawUpdateRepository;
import com.bolgemana.domain.SummarizeStatus;
import com.bolgemana.domain.Tool;
import com.bolgemana.domain.ToolRepository;
import com.bolgemana.domain.UpdateSummary;
import com.bolgemana.domain.UpdateSummaryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.BDDMockito.BDDMyOngoingStubbing;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class UpdateSummarizeServiceTest {

    private static final LocalDate DIGEST_DATE = LocalDate.of(2026, 12, 2);
    private static final LocalDateTime COLLECTED_AT = LocalDateTime.of(2026, 12, 1, 10, 0);

    @Autowired
    private UpdateSummarizeService updateSummarizeService;

    @Autowired
    private RawUpdateRepository rawUpdateRepository;

    @Autowired
    private UpdateSummaryRepository updateSummaryRepository;

    @Autowired
    private ToolRepository toolRepository;

    @MockitoBean(enforceOverride = true)
    private UpdateSummarizer updateSummarizer;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @TestBean(methodName = "fixedClock", enforceOverride = true)
    private Clock clock;

    static Clock fixedClock() {
        return Clock.fixed(Instant.parse("2026-12-01T15:00:00Z"), ZoneOffset.UTC);
    }

    private Tool tool;

    @BeforeEach
    void setUp() {
        updateSummaryRepository.deleteAllInBatch();
        rawUpdateRepository.deleteAllInBatch();
        toolRepository.deleteAllInBatch();
        tool = toolRepository.save(ToolFixture.of("codex", "Codex"));
    }

    @Nested
    class Summarize {

        @Test
        @DisplayName("수집 순서대로 재시도 대상을 처리하고 완료 건과 실패 3회 건을 제외한다")
        void summarizesEligibleUpdatesInCollectedOrder() {
            RawUpdate pending = saveRawUpdate(101L, "0.174.1", COLLECTED_AT.plusSeconds(1));
            RawUpdate retryable = saveRawUpdate(102L, "0.174.2", COLLECTED_AT);
            retryable.markSummarizeFailed();
            retryable.markSummarizeFailed();
            rawUpdateRepository.save(retryable);
            RawUpdate exhausted = saveRawUpdate(103L, "0.174.3", COLLECTED_AT);
            for (int i = 0; i < 3; i++) {
                exhausted.markSummarizeFailed();
            }
            rawUpdateRepository.save(exhausted);
            RawUpdate done = saveRawUpdate(104L, "0.174.4", COLLECTED_AT);
            done.markSummarized();
            rawUpdateRepository.save(done);

            var pendingResult = new SummarizeResult("rust-v0.174.1 - 신규 기능", "- 신규 기능을 추가했다.");
            var retryResult = new SummarizeResult("rust-v0.174.2 - 오류 수정", "- 실행 오류를 수정했다.");
            givenSummarize(pending).willReturn(pendingResult);
            givenSummarize(retryable)
                    .willAnswer(invocation -> {
                        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
                        assertThat(TransactionSynchronizationManager.getResourceMap()).isEmpty();
                        return retryResult;
                    });

            updateSummarizeService.summarize();
            updateSummarizeService.summarize();

            var calls = inOrder(updateSummarizer);
            calls.verify(updateSummarizer).summarize(retryable.getRawTitle(), retryable.getReleaseVersion(), retryable.getRawBody());
            calls.verify(updateSummarizer).summarize(pending.getRawTitle(), pending.getReleaseVersion(), pending.getRawBody());
            verifyNoMoreInteractions(updateSummarizer);
            assertThat(updateSummaryRepository.findAll())
                    .extracting(UpdateSummary::getRawUpdateId, UpdateSummary::getToolId,
                            UpdateSummary::getTitle, UpdateSummary::getContent, UpdateSummary::getSourceUrl,
                            UpdateSummary::getDigestDate)
                    .containsExactlyInAnyOrder(
                            tuple(retryable.getId(), tool.getId(), retryResult.title(), retryResult.content(),
                                    retryable.getSourceUrl(), DIGEST_DATE),
                            tuple(pending.getId(), tool.getId(), pendingResult.title(), pendingResult.content(),
                                    pending.getSourceUrl(), DIGEST_DATE)
                    );
            assertThat(rawUpdateRepository.findAll())
                    .extracting(RawUpdate::getId, RawUpdate::getSummarizeStatus, RawUpdate::getRetryCount)
                    .containsExactlyInAnyOrder(
                            tuple(pending.getId(), SummarizeStatus.DONE, 0),
                            tuple(retryable.getId(), SummarizeStatus.DONE, 2),
                            tuple(exhausted.getId(), SummarizeStatus.FAILED, 3),
                            tuple(done.getId(), SummarizeStatus.DONE, 0)
                    );
        }

        @Test
        @DisplayName("요약 실패 후 다음 건을 처리하고 빈 요약은 원제와 함께 보존한다")
        void continuesAfterFailureAndStoresEmptySummary() {
            RawUpdate failed = saveRawUpdate(101L, "0.174.1", COLLECTED_AT);
            RawUpdate empty = saveRawUpdate(102L, "0.174.2", COLLECTED_AT);
            givenSummarize(failed)
                    .willThrow(new SummarizeException("OpenAI 요약 요청 실패 (context_length_exceeded)"));
            givenSummarize(empty)
                    .willReturn(new SummarizeResult("빈 요약의 제목", ""));

            updateSummarizeService.summarize();

            var calls = inOrder(updateSummarizer);
            calls.verify(updateSummarizer).summarize(failed.getRawTitle(), failed.getReleaseVersion(), failed.getRawBody());
            calls.verify(updateSummarizer).summarize(empty.getRawTitle(), empty.getReleaseVersion(), empty.getRawBody());
            assertThat(updateSummaryRepository.findAll())
                    .extracting(UpdateSummary::getRawUpdateId, UpdateSummary::getTitle, UpdateSummary::getContent)
                    .containsExactly(tuple(empty.getId(), empty.getRawTitle(), ""));
            assertThat(rawUpdateRepository.findAll())
                    .extracting(RawUpdate::getId, RawUpdate::getSummarizeStatus, RawUpdate::getRetryCount)
                    .containsExactlyInAnyOrder(
                            tuple(failed.getId(), SummarizeStatus.FAILED, 1),
                            tuple(empty.getId(), SummarizeStatus.DONE, 0)
                    );
        }

        @Test
        @DisplayName("요약 저장이 실패하면 원본을 FAILED로 남기고 다음 건의 저장을 완료한다")
        void isolatesDatabaseWriteFailure() {
            RawUpdate oversized = saveRawUpdate(101L, "0.174.1", COLLECTED_AT);
            RawUpdate valid = saveRawUpdate(102L, "0.174.2", COLLECTED_AT);
            givenSummarize(oversized).willReturn(new SummarizeResult("긴 본문", "- 변경 사항\n".repeat(10_000)));
            givenSummarize(valid).willReturn(new SummarizeResult("정상 요약", "- 오류를 수정했다."));

            updateSummarizeService.summarize();

            assertThat(updateSummaryRepository.findAll())
                    .extracting(UpdateSummary::getRawUpdateId)
                    .containsExactly(valid.getId());
            assertThat(rawUpdateRepository.findAll())
                    .extracting(RawUpdate::getId, RawUpdate::getSummarizeStatus, RawUpdate::getRetryCount)
                    .containsExactlyInAnyOrder(
                            tuple(oversized.getId(), SummarizeStatus.FAILED, 1),
                            tuple(valid.getId(), SummarizeStatus.DONE, 0)
                    );
        }

        @Test
        @DisplayName("기존 요약 행이 있으면 원본 상태와 관계없이 모델을 다시 호출하지 않는다")
        void skipsAnExistingSummary() {
            RawUpdate raw = saveRawUpdate(101L, "0.174.1", COLLECTED_AT);
            updateSummaryRepository.save(UpdateSummary.create(raw, "기존 요약", "- 신규 기능", COLLECTED_AT));

            updateSummarizeService.summarize();

            verifyNoInteractions(updateSummarizer);
            assertThat(updateSummaryRepository.findAll())
                    .extracting(UpdateSummary::getTitle)
                    .containsExactly("기존 요약");
        }

        @Test
        @DisplayName("외부 트랜잭션이 열려 있으면 모델을 호출하기 전에 거부한다")
        void rejectsAnExistingTransaction() {
            assertThatThrownBy(() ->
                    transactionTemplate.executeWithoutResult(status -> updateSummarizeService.summarize()))
                    .isInstanceOf(IllegalTransactionStateException.class);

            verifyNoInteractions(updateSummarizer);
        }
    }

    private BDDMyOngoingStubbing<SummarizeResult> givenSummarize(RawUpdate update) {
        return given(updateSummarizer.summarize(update.getRawTitle(), update.getReleaseVersion(), update.getRawBody()));
    }

    private RawUpdate saveRawUpdate(Long externalId, String name, LocalDateTime collectedAt) {
        return rawUpdateRepository.save(GithubReleaseResponseFixture.official(externalId, name)
                .toCollectedUpdate()
                .toRawUpdate(tool.getId(), collectedAt));
    }
}
