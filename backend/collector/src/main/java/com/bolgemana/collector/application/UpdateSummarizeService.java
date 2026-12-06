package com.bolgemana.collector.application;

import com.bolgemana.collector.application.summarizer.UpdateSummarizer;
import com.bolgemana.collector.application.summarizer.dto.SummarizeResult;
import com.bolgemana.collector.support.error.SummarizeException;
import com.bolgemana.domain.RawUpdate;
import com.bolgemana.domain.RawUpdateRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Service
public class UpdateSummarizeService {

    private static final ZoneId DIGEST_ZONE = ZoneId.of("Asia/Seoul");
    private static final Logger log = LoggerFactory.getLogger(UpdateSummarizeService.class);

    private final UpdateSummarizer updateSummarizer;
    private final RawUpdateRepository rawUpdateRepository;
    private final UpdateSummaryWriter updateSummaryWriter;
    private final Clock clock;

    public UpdateSummarizeService(
            UpdateSummarizer updateSummarizer,
            RawUpdateRepository rawUpdateRepository,
            UpdateSummaryWriter updateSummaryWriter,
            Clock clock
    ) {
        this.updateSummarizer = updateSummarizer;
        this.rawUpdateRepository = rawUpdateRepository;
        this.updateSummaryWriter = updateSummaryWriter;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.NEVER)
    public synchronized void summarize() {
        for (Long rawUpdateId : rawUpdateRepository.findIdsToSummarize(RawUpdate.MAX_SUMMARIZE_FAILURES)) {
            summarizeBy(rawUpdateId);
        }
    }

    private void summarizeBy(Long rawUpdateId) {
        RawUpdate rawUpdate = rawUpdateRepository.findById(rawUpdateId).orElse(null);
        if (rawUpdate == null || !rawUpdate.canSummarize()) {
            return;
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

            LocalDateTime summarizedAt = LocalDateTime.ofInstant(clock.instant(), DIGEST_ZONE);
            updateSummaryWriter.save(rawUpdateId, title, content, summarizedAt);
        } catch (RuntimeException e) {
            recordFailure(rawUpdate, e);
        }
    }

    private void recordFailure(RawUpdate rawUpdate, RuntimeException failure) {
        String reason = failure instanceof SummarizeException ? failure.getMessage() : failure.getClass().getSimpleName();
        log.warn("[요약] 처리 실패 rawUpdateId={}, toolId={}, version={}, sourceUrl={}, reason={}",
                rawUpdate.getId(), rawUpdate.getToolId(), rawUpdate.getReleaseVersion(), rawUpdate.getSourceUrl(), reason);

        try {
            updateSummaryWriter.markFailed(rawUpdate.getId());
        } catch (RuntimeException e) {
            log.error("[요약] 실패 상태 저장 실패 rawUpdateId={}", rawUpdate.getId(), e);
        }
    }
}
