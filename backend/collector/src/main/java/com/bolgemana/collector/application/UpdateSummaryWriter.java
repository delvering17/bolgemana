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
        RawUpdate rawUpdate = rawUpdateRepository.findByIdForUpdate(rawUpdateId).orElse(null);
        if (rawUpdate == null || updateSummaryRepository.existsByRawUpdateId(rawUpdateId) || !rawUpdate.startSummarizing()) {
            return Optional.empty();
        }
        return Optional.of(rawUpdate);
    }

    @Transactional
    public void save(Long rawUpdateId, String title, String content) {
        RawUpdate rawUpdate = findByIdForUpdate(rawUpdateId);
        if (rawUpdate.getSummarizeStatus() == SummarizeStatus.DONE
                && updateSummaryRepository.existsByRawUpdateId(rawUpdateId)) {
            return;
        }
        rawUpdate.markSummarized();
        updateSummaryRepository.save(UpdateSummary.create(rawUpdate, title, content, KoreanTime.now()));
    }

    @Transactional
    public void markFailed(Long rawUpdateId) {
        findByIdForUpdate(rawUpdateId).markSummarizeFailed();
    }

    @Transactional
    public void markSaveFailed(Long rawUpdateId) {
        findByIdForUpdate(rawUpdateId).markSummarySaveFailed();
    }

    @Transactional
    public void markInputTooLong(Long rawUpdateId) {
        findByIdForUpdate(rawUpdateId).markSummaryInputTooLong();
    }

    @Transactional
    public void resetForManualRetry(Long rawUpdateId) {
        findByIdForUpdate(rawUpdateId).resetSummarizing();
    }

    private RawUpdate findByIdForUpdate(Long rawUpdateId) {
        return rawUpdateRepository.findByIdForUpdate(rawUpdateId)
                .orElseThrow(() -> new IllegalStateException("원본 업데이트가 없습니다. rawUpdateId=" + rawUpdateId));
    }
}
