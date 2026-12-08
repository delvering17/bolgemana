package com.bolgemana.collector.application;

import com.bolgemana.collector.application.summarizer.UpdateSummarizer;
import com.bolgemana.collector.application.summarizer.dto.SummarizeResult;
import com.bolgemana.collector.support.error.SummarizeException;
import com.bolgemana.collector.support.error.SummaryInputTooLongException;
import com.bolgemana.domain.RawUpdate;
import com.bolgemana.domain.RawUpdateRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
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
    public void summarize() {
        for (Long rawUpdateId : rawUpdateRepository.findIdsToSummarize(RawUpdate.MAX_SUMMARIZE_FAILURES)) {
            summarizeBy(rawUpdateId);
        }
    }

    @Transactional(propagation = Propagation.NEVER)
    public SummaryOutcome retry(Long rawUpdateId) {
        updateSummaryWriter.resetInterruptedOrOversized(rawUpdateId);
        return summarizeBy(rawUpdateId);
    }

    private SummaryOutcome summarizeBy(Long rawUpdateId) {
        RawUpdate rawUpdate;
        try {
            rawUpdate = updateSummaryWriter.claim(rawUpdateId).orElse(null);
        } catch (RuntimeException e) {
            log.error("[요약] 선점 실패 rawUpdateId={}", rawUpdateId, e);
            return SummaryOutcome.FAILED;
        }
        if (rawUpdate == null) {
            return SummaryOutcome.NOT_CLAIMED;
        }

        try {
            SummarizeResult result = updateSummarizer.summarize(
                    rawUpdate.getRawTitle(), rawUpdate.getReleaseVersion(), rawUpdate.getRawBody());
            if (result == null || result.content() == null) {
                throw new SummarizeException("요약 응답에 본문 필드가 없습니다.");
            }

            String content = result.content().isBlank() ? "" : result.content();
            String title = content.isEmpty() ? rawUpdate.getRawTitle() : result.title();
            if (title == null || title.isBlank()) {
                throw new SummarizeException("요약 응답에 제목이 없습니다.");
            }
            if (!content.isEmpty() && (title.contains("\n") || title.contains("\r"))) {
                throw new SummarizeException("요약 제목은 한 줄이어야 합니다.");
            }

            updateSummaryWriter.save(rawUpdateId, title, content);
            return SummaryOutcome.COMPLETED;
        } catch (RuntimeException e) {
            return recordFailure(rawUpdate, e);
        }
    }

    private SummaryOutcome recordFailure(RawUpdate rawUpdate, RuntimeException failure) {
        String reason = failure instanceof SummarizeException ? failure.getMessage() : failure.getClass().getSimpleName();
        log.warn("[요약] 처리 실패 rawUpdateId={}, toolId={}, version={}, sourceUrl={}, reason={}",
                rawUpdate.getId(), rawUpdate.getToolId(), rawUpdate.getReleaseVersion(), rawUpdate.getSourceUrl(), reason);

        try {
            if (failure instanceof SummaryInputTooLongException) {
                updateSummaryWriter.markInputTooLong(rawUpdate.getId());
                return SummaryOutcome.INPUT_TOO_LONG;
            }
            updateSummaryWriter.markFailed(rawUpdate.getId());
        } catch (RuntimeException e) {
            log.error("[요약] 실패 상태 저장 실패 rawUpdateId={}", rawUpdate.getId(), e);
        }
        return SummaryOutcome.FAILED;
    }
}
