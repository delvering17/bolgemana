package com.bolgemana.collector.application;

import com.bolgemana.collector.application.summarizer.UpdateSummarizer;
import com.bolgemana.collector.application.summarizer.dto.SummarizeResult;
import com.bolgemana.collector.support.error.SummarizeException;
import com.bolgemana.collector.support.error.SummarizeException.Reason;
import com.bolgemana.collector.support.error.SummaryInputTooLongException;
import com.bolgemana.domain.RawUpdate;
import com.bolgemana.domain.RawUpdateRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UpdateSummarizeService {

    private static final Logger log = LoggerFactory.getLogger(UpdateSummarizeService.class);

    private final UpdateSummarizer updateSummarizer;
    private final RawUpdateRepository rawUpdateRepository;
    private final UpdateSummaryWriter updateSummaryWriter;

    public UpdateSummarizeService(
            UpdateSummarizer updateSummarizer,
            RawUpdateRepository rawUpdateRepository,
            UpdateSummaryWriter updateSummaryWriter
    ) {
        this.updateSummarizer = updateSummarizer;
        this.rawUpdateRepository = rawUpdateRepository;
        this.updateSummaryWriter = updateSummaryWriter;
    }

    @Transactional(propagation = Propagation.NEVER)
    public SummaryRun summarize() {
        int completed = 0;
        int skipped = 0;
        int failed = 0;
        for (Long rawUpdateId : rawUpdateRepository.findIdsToSummarize(RawUpdate.MAX_SUMMARIZE_FAILURES)) {
            switch (claimAndSummarize(rawUpdateId)) {
                case COMPLETED -> completed++;
                case NOT_CLAIMED -> skipped++;
                case FAILED, SAVE_FAILED, INPUT_TOO_LONG -> failed++;
            }
        }
        SummaryRun run = new SummaryRun(completed, skipped, failed);
        log.info("[요약] 실행 결과 {}", run);
        return run;
    }

    @Transactional(propagation = Propagation.NEVER)
    public SummaryOutcome retry(Long rawUpdateId) {
        updateSummaryWriter.resetForManualRetry(rawUpdateId);
        return claimAndSummarize(rawUpdateId);
    }

    private SummaryOutcome claimAndSummarize(Long rawUpdateId) {
        RawUpdate rawUpdate;
        try {
            rawUpdate = updateSummaryWriter.claim(rawUpdateId).orElse(null);
        } catch (RuntimeException e) {
            log.error("[요약] 선점 실패 rawUpdateId={}, code=SUMMARY_CLAIM_FAILED", rawUpdateId, e);
            return SummaryOutcome.FAILED;
        }
        if (rawUpdate == null) {
            return SummaryOutcome.NOT_CLAIMED;
        }

        NormalizedSummary result;
        try {
            result = NormalizedSummary.from(requestSummary(rawUpdate), rawUpdate.getRawTitle());
        } catch (SummarizeException e) {
            return recordFailure(rawUpdate, e);
        }

        try {
            saveSummaryWithRetry(rawUpdateId, result);
            return SummaryOutcome.COMPLETED;
        } catch (RuntimeException e) {
            recordSaveFailure(rawUpdate, e);
            return SummaryOutcome.SAVE_FAILED;
        }
    }

    private void saveSummaryWithRetry(Long rawUpdateId, NormalizedSummary result) {
        try {
            updateSummaryWriter.save(rawUpdateId, result);
        } catch (TransientDataAccessException | CannotCreateTransactionException firstFailure) {
            log.warn("[요약] 동일 응답 저장 재시도 rawUpdateId={}, cause={}", rawUpdateId, firstFailure.getClass().getSimpleName());
            updateSummaryWriter.save(rawUpdateId, result);
        }
    }

    private SummarizeResult requestSummary(RawUpdate rawUpdate) {
        try {
            return updateSummarizer.summarize(rawUpdate.getRawTitle(), rawUpdate.getReleaseVersion(), rawUpdate.getRawBody());
        } catch (SummarizeException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new SummarizeException(Reason.SUMMARY_REQUEST_FAILED, "모델에 요약을 요청하지 못했습니다.", e);
        }
    }

    private void recordSaveFailure(RawUpdate rawUpdate, RuntimeException cause) {
        logFailure(rawUpdate, new SummarizeException(Reason.SUMMARY_SAVE_FAILED, "요약을 DB에 저장하지 못했습니다.", cause));
        try {
            updateSummaryWriter.markSaveFailed(rawUpdate.getId());
        } catch (RuntimeException e) {
            log.error("[요약] 저장 실패 상태 기록 불가 rawUpdateId={}, code=SUMMARY_FAILURE_STATE_SAVE_FAILED", rawUpdate.getId(), e);
        }
    }

    private SummaryOutcome recordFailure(RawUpdate rawUpdate, SummarizeException failure) {
        logFailure(rawUpdate, failure);
        try {
            if (failure instanceof SummaryInputTooLongException) {
                updateSummaryWriter.markInputTooLong(rawUpdate.getId());
                return SummaryOutcome.INPUT_TOO_LONG;
            }
            updateSummaryWriter.markFailed(rawUpdate.getId());
        } catch (RuntimeException e) {
            log.error("[요약] 실패 상태 저장 실패 rawUpdateId={}, code=SUMMARY_FAILURE_STATE_SAVE_FAILED", rawUpdate.getId(), e);
        }
        return SummaryOutcome.FAILED;
    }

    private static void logFailure(RawUpdate rawUpdate, SummarizeException failure) {
        Throwable cause = failure.getCause();
        log.warn("[요약] 처리 실패 rawUpdateId={}, toolId={}, version={}, sourceUrl={}, code={}, reason={}, cause={}",
                rawUpdate.getId(), rawUpdate.getToolId(), rawUpdate.getReleaseVersion(), rawUpdate.getSourceUrl(),
                failure.getErrorCode(), failure.getMessage(), cause == null ? null : cause.getClass().getSimpleName());
    }

    public record SummaryRun(int completedCount, int skippedCount, int failedCount) {
    }
}
