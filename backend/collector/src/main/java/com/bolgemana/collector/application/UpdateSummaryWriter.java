package com.bolgemana.collector.application;

import com.bolgemana.domain.RawUpdate;
import com.bolgemana.domain.RawUpdateRepository;
import com.bolgemana.domain.SummarizeStatus;
import com.bolgemana.domain.UpdateSummary;
import com.bolgemana.domain.UpdateSummaryRepository;
import com.bolgemana.time.KoreanTime;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
class UpdateSummaryWriter {

    private final RawUpdateRepository rawUpdateRepository;
    private final UpdateSummaryRepository updateSummaryRepository;

    UpdateSummaryWriter(RawUpdateRepository rawUpdateRepository, UpdateSummaryRepository updateSummaryRepository) {
        this.rawUpdateRepository = rawUpdateRepository;
        this.updateSummaryRepository = updateSummaryRepository;
    }

    @Transactional
    public Optional<RawUpdate> claim(Long rawUpdateId) {
        Optional<RawUpdate> pending = rawUpdateRepository.findByIdForUpdate(rawUpdateId)
                .filter(RawUpdate::canSummarize)
                .filter(update -> !updateSummaryRepository.existsByRawUpdateId(rawUpdateId));
        pending.ifPresent(RawUpdate::startSummarizing);
        return pending;
    }

    @Transactional
    public void save(Long rawUpdateId, String title, String content) {
        RawUpdate rawUpdate = claimedUpdate(rawUpdateId);
        updateSummaryRepository.save(UpdateSummary.create(rawUpdate, title, content, KoreanTime.now()));
        rawUpdate.markSummarized();
    }

    @Transactional
    public void markFailed(Long rawUpdateId) {
        claimedUpdate(rawUpdateId).markSummarizeFailed();
    }

    @Transactional
    public void markInputTooLong(Long rawUpdateId) {
        claimedUpdate(rawUpdateId).markSummaryInputTooLong();
    }

    @Transactional
    public void resetInterruptedOrOversized(Long rawUpdateId) {
        RawUpdate rawUpdate = rawUpdateRepository.findByIdForUpdate(rawUpdateId)
                .filter(update -> update.getSummarizeStatus() == SummarizeStatus.SUMMARIZING
                        || update.getSummarizeStatus() == SummarizeStatus.INPUT_TOO_LONG)
                .orElseThrow(() -> new IllegalStateException("요약 재실행 대상이 아닙니다. rawUpdateId=" + rawUpdateId));
        rawUpdate.resetSummarizing();
    }

    private RawUpdate claimedUpdate(Long rawUpdateId) {
        return rawUpdateRepository.findByIdForUpdate(rawUpdateId)
                .filter(update -> update.getSummarizeStatus() == SummarizeStatus.SUMMARIZING)
                .orElseThrow(() -> new IllegalStateException("요약 작업을 선점하지 않았습니다. rawUpdateId=" + rawUpdateId));
    }
}
