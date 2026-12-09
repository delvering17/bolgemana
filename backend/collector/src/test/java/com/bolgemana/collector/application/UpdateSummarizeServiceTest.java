package com.bolgemana.collector.application;

import com.bolgemana.collector.application.summarizer.UpdateSummarizer;
import com.bolgemana.collector.application.summarizer.dto.SummarizeResult;
import com.bolgemana.collector.support.error.SummarizeException;
import com.bolgemana.collector.support.error.SummarizeException.Reason;
import com.bolgemana.collector.support.error.SummaryInputTooLongException;
import com.bolgemana.collector.support.fixture.GithubReleaseResponseFixture;
import com.bolgemana.collector.support.fixture.ToolFixture;
import com.bolgemana.domain.RawUpdate;
import com.bolgemana.domain.RawUpdateRepository;
import com.bolgemana.domain.SummarizeStatus;
import com.bolgemana.domain.Tool;
import com.bolgemana.domain.ToolRepository;
import com.bolgemana.domain.UpdateSummary;
import com.bolgemana.domain.UpdateSummaryRepository;
import com.bolgemana.time.KoreanTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.BDDMockito.BDDMyOngoingStubbing;
import org.mockito.InOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "bolgemana.digest.cron=0 0 0 * * *")
@ExtendWith(OutputCaptureExtension.class)
class UpdateSummarizeServiceTest {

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

    @MockitoSpyBean
    private UpdateSummaryWriter updateSummaryWriter;

    @Autowired
    private TransactionTemplate transactionTemplate;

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
        @DisplayName("모델 호출이 진행 중인 원본은 다른 실행에서 요약하지 않는다")
        void preventsConcurrentModelCalls() throws Exception {
            RawUpdate raw = saveRawUpdate(101L, "0.174.1", COLLECTED_AT);
            CountDownLatch modelStarted = new CountDownLatch(1);
            CountDownLatch releaseModel = new CountDownLatch(1);
            givenSummarize(raw).willAnswer(invocation -> {
                modelStarted.countDown();
                assertThat(releaseModel.await(5, TimeUnit.SECONDS)).isTrue();
                return new SummarizeResult("신규 기능", "- 추가된 기능");
            });

            try (ExecutorService workers = Executors.newFixedThreadPool(2)) {
                Future<?> first = workers.submit(updateSummarizeService::summarize);
                try {
                    assertThat(modelStarted.await(5, TimeUnit.SECONDS)).isTrue();
                    workers.submit(updateSummarizeService::summarize).get(5, TimeUnit.SECONDS);
                    assertThat(rawUpdateRepository.findById(raw.getId())).hasValueSatisfying(update ->
                            assertThat(update.getSummarizeStatus()).isEqualTo(SummarizeStatus.SUMMARIZING));
                } finally {
                    releaseModel.countDown();
                }
                first.get(5, TimeUnit.SECONDS);
            }

            org.mockito.Mockito.verify(updateSummarizer).summarize(raw.getRawTitle(), raw.getReleaseVersion(), raw.getRawBody());
            assertThat(updateSummaryRepository.count()).isOne();
        }

        @Test
        @DisplayName("긴 원문은 보존하고 모델 한도 조정 후 지정한 건을 다시 시도할 수 있다")
        void preservesOversizedInputForManualRetry() {
            RawUpdate raw = saveRawUpdate(101L, "0.174.1", COLLECTED_AT);
            givenSummarize(raw).willThrow(new SummaryInputTooLongException("요약 입력 토큰 한도 초과"))
                    .willReturn(new SummarizeResult("신규 기능", "- 추가된 기능"));

            updateSummarizeService.summarize();
            updateSummarizeService.summarize();

            assertThat(updateSummaryRepository.count()).isZero();
            assertThat(rawUpdateRepository.findById(raw.getId())).hasValueSatisfying(update -> {
                assertThat(update.getSummarizeStatus()).isEqualTo(SummarizeStatus.INPUT_TOO_LONG);
                assertThat(update.getRawBody()).isEqualTo(raw.getRawBody());
                assertThat(update.getRetryCount()).isZero();
            });

            assertThat(updateSummarizeService.retry(raw.getId())).isEqualTo(SummaryOutcome.COMPLETED);

            assertThat(updateSummaryRepository.count()).isOne();
        }

        @Test
        @DisplayName("중단된 요약의 수동 재실행이 실패하면 상태와 처리 결과를 모두 기록한다")
        void reportsManualRetryFailure() {
            RawUpdate raw = saveRawUpdate(101L, "0.174.1", COLLECTED_AT);
            assertThat(raw.startSummarizing()).isTrue();
            rawUpdateRepository.save(raw);
            givenSummarize(raw).willThrow(new SummarizeException(Reason.SUMMARY_REQUEST_FAILED, "모델 호출 실패"));

            assertThat(updateSummarizeService.retry(raw.getId())).isEqualTo(SummaryOutcome.FAILED);

            assertThat(rawUpdateRepository.findById(raw.getId())).hasValueSatisfying(update -> {
                assertThat(update.getSummarizeStatus()).isEqualTo(SummarizeStatus.FAILED);
                assertThat(update.getRetryCount()).isOne();
            });
            assertThat(updateSummaryRepository.count()).isZero();
        }

        @Test
        @DisplayName("완료된 요약을 재실행하면 현재 상태와 재실행 가능 상태를 알려준다")
        void explainsRejectedRetry() {
            RawUpdate raw = saveRawUpdate(101L, "0.174.1", COLLECTED_AT);
            raw.startSummarizing();
            raw.markSummarized();
            rawUpdateRepository.save(raw);

            assertThatThrownBy(() -> updateSummarizeService.retry(raw.getId()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("rawUpdateId=" + raw.getId(), "currentStatus=DONE",
                            "allowedStatuses=[SUMMARIZING, INPUT_TOO_LONG, SAVE_FAILED]");
            verifyNoInteractions(updateSummarizer);
        }

        @Test
        @DisplayName("수집 순서대로 재시도 대상을 처리하고 완료 건과 실패 3회 건을 제외한다")
        void summarizesEligibleUpdatesInCollectedOrder() {
            RawUpdate pending = saveRawUpdate(101L, "0.174.1", COLLECTED_AT.plusSeconds(1));
            RawUpdate retryable = saveRawUpdate(102L, "0.174.2", COLLECTED_AT);
            for (int attempt = 0; attempt < 2; attempt++) {
                retryable.startSummarizing();
                retryable.markSummarizeFailed();
            }
            rawUpdateRepository.save(retryable);
            RawUpdate exhausted = saveRawUpdate(103L, "0.174.3", COLLECTED_AT);
            for (int i = 0; i < 3; i++) {
                exhausted.startSummarizing();
                exhausted.markSummarizeFailed();
            }
            rawUpdateRepository.save(exhausted);
            RawUpdate done = saveRawUpdate(104L, "0.174.4", COLLECTED_AT);
            done.startSummarizing();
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

            LocalDate firstIssueDate = KoreanTime.today().plusDays(1);
            updateSummarizeService.summarize();
            updateSummarizeService.summarize();
            LocalDate lastIssueDate = KoreanTime.today().plusDays(1);

            InOrder calls = inOrder(updateSummarizer);
            calls.verify(updateSummarizer).summarize(retryable.getRawTitle(), retryable.getReleaseVersion(), retryable.getRawBody());
            calls.verify(updateSummarizer).summarize(pending.getRawTitle(), pending.getReleaseVersion(), pending.getRawBody());
            verifyNoMoreInteractions(updateSummarizer);
            assertThat(updateSummaryRepository.findAll())
                    .allSatisfy(summary -> assertThat(summary.getDigestDate()).isBetween(firstIssueDate, lastIssueDate))
                    .extracting(UpdateSummary::getRawUpdateId, UpdateSummary::getToolId,
                            UpdateSummary::getTitle, UpdateSummary::getContent, UpdateSummary::getSourceUrl)
                    .containsExactlyInAnyOrder(
                            tuple(retryable.getId(), tool.getId(), retryResult.title(), retryResult.content(),
                                    retryable.getSourceUrl()),
                            tuple(pending.getId(), tool.getId(), pendingResult.title(), pendingResult.content(),
                                    pending.getSourceUrl())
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
        void continuesAfterFailureAndStoresEmptySummary(CapturedOutput output) {
            RawUpdate failed = saveRawUpdate(101L, "0.174.1", COLLECTED_AT);
            RawUpdate empty = saveRawUpdate(102L, "0.174.2", COLLECTED_AT);
            givenSummarize(failed)
                    .willThrow(new SummarizeException(Reason.SUMMARY_REQUEST_FAILED, "OpenAI 요약 요청 실패"));
            givenSummarize(empty)
                    .willReturn(new SummarizeResult("빈 요약의 제목", ""));

            updateSummarizeService.summarize();

            assertThat(output.getOut()).contains("code=SUMMARY_REQUEST_FAILED");
            InOrder calls = inOrder(updateSummarizer);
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
        @DisplayName("예상하지 못한 모델 호출 오류도 실패를 기록하고 다음 원본을 요약한다")
        void isolatesUnexpectedModelFailure(CapturedOutput output) {
            RawUpdate failed = saveRawUpdate(101L, "0.174.1", COLLECTED_AT);
            RawUpdate valid = saveRawUpdate(102L, "0.174.2", COLLECTED_AT);
            givenSummarize(failed).willThrow(new IllegalStateException("unexpected model failure"));
            givenSummarize(valid).willReturn(new SummarizeResult("기능 추가", "- 새 기능"));

            assertThat(updateSummarizeService.summarize()).isEqualTo(new UpdateSummarizeService.SummaryRun(1, 0, 1));

            assertThat(output.getOut()).contains("code=SUMMARY_REQUEST_FAILED", "cause=IllegalStateException");
            assertThat(rawUpdateRepository.findById(failed.getId())).hasValueSatisfying(update ->
                    assertThat(update.getSummarizeStatus()).isEqualTo(SummarizeStatus.FAILED));
        }

        @Test
        @DisplayName("요약 저장이 실패하면 원본을 FAILED로 남기고 다음 건의 저장을 완료한다")
        void rejectsOutputLargerThanTheDatabaseColumn(CapturedOutput output) {
            RawUpdate oversized = saveRawUpdate(101L, "0.174.1", COLLECTED_AT);
            RawUpdate valid = saveRawUpdate(102L, "0.174.2", COLLECTED_AT);
            givenSummarize(oversized).willReturn(new SummarizeResult("긴 본문", "- 변경 사항\n".repeat(10_000)));
            givenSummarize(valid).willReturn(new SummarizeResult("정상 요약", "- 오류를 수정했다."));

            updateSummarizeService.summarize();

            assertThat(output.getOut()).contains("code=SUMMARY_RESPONSE_INVALID", "저장 가능한 바이트 수를 초과");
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
        @DisplayName("일시적인 저장 실패가 발생하면 같은 모델 응답을 다시 저장한다")
        void retriesTheSaveWithTheSameModelResponse() {
            RawUpdate raw = saveRawUpdate(101L, "0.174.1", COLLECTED_AT);
            SummarizeResult response = new SummarizeResult("정상 요약", "- 오류를 수정했다.");
            NormalizedSummary summary = NormalizedSummary.from(response, raw.getRawTitle());
            givenSummarize(raw).willReturn(response);
            doThrow(new TransientDataAccessResourceException("일시적인 DB 오류"))
                    .doCallRealMethod().when(updateSummaryWriter).save(raw.getId(), summary);

            updateSummarizeService.summarize();

            assertThat(updateSummaryRepository.findAll()).extracting(UpdateSummary::getTitle).containsExactly(response.title());
            assertThat(rawUpdateRepository.findById(raw.getId())).hasValueSatisfying(update ->
                    assertThat(update.getSummarizeStatus()).isEqualTo(SummarizeStatus.DONE));
            verify(updateSummarizer).summarize(raw.getRawTitle(), raw.getReleaseVersion(), raw.getRawBody());
        }

        @Test
        @DisplayName("요약 저장 실패를 별도 상태로 기록하고 다음 배치에서 모델을 다시 호출하지 않는다")
        void skipsAutomaticModelCallsAfterSaveFailure() {
            RawUpdate raw = saveRawUpdate(101L, "0.174.1", COLLECTED_AT);
            SummarizeResult response = new SummarizeResult("정상 요약", "- 오류를 수정했다.");
            NormalizedSummary summary = NormalizedSummary.from(response, raw.getRawTitle());
            givenSummarize(raw).willReturn(response);
            doThrow(new DataAccessResourceFailureException("DB 저장 실패"))
                    .when(updateSummaryWriter).save(raw.getId(), summary);

            updateSummarizeService.summarize();
            updateSummarizeService.summarize();

            assertThat(updateSummaryRepository.count()).isZero();
            assertThat(rawUpdateRepository.findById(raw.getId())).hasValueSatisfying(update ->
                    assertThat(update.getSummarizeStatus()).isEqualTo(SummarizeStatus.SAVE_FAILED));
            verify(updateSummarizer).summarize(raw.getRawTitle(), raw.getReleaseVersion(), raw.getRawBody());
        }

        @Test
        @DisplayName("기존 요약 행이 있으면 원본 상태와 관계없이 모델을 다시 호출하지 않는다")
        void skipsAnExistingSummary() {
            RawUpdate raw = saveRawUpdate(101L, "0.174.1", COLLECTED_AT);
            updateSummaryRepository.save(UpdateSummary.create(raw, "기존 요약", "- 신규 기능", COLLECTED_AT, COLLECTED_AT.toLocalDate()));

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
