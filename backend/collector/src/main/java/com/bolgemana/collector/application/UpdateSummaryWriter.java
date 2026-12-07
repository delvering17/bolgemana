package com.bolgemana.collector.application;

import com.bolgemana.domain.RawUpdate;
import com.bolgemana.domain.RawUpdateRepository;
import com.bolgemana.domain.UpdateSummary;
import com.bolgemana.domain.UpdateSummaryRepository;
import com.bolgemana.time.KoreanTime;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class UpdateSummaryWriter {

    private final RawUpdateRepository rawUpdateRepository;
    private final UpdateSummaryRepository updateSummaryRepository;

    UpdateSummaryWriter(RawUpdateRepository rawUpdateRepository, UpdateSummaryRepository updateSummaryRepository) {
        this.rawUpdateRepository = rawUpdateRepository;
        this.updateSummaryRepository = updateSummaryRepository;
    }

    @Transactional
    public void save(Long rawUpdateId, String title, String content) {
        rawUpdateRepository.findByIdForUpdate(rawUpdateId)
                .filter(RawUpdate::canSummarize)
                .ifPresent(rawUpdate -> {
                    updateSummaryRepository.save(UpdateSummary.create(rawUpdate, title, content, KoreanTime.now()));
                    rawUpdate.markSummarized();
                });
    }

    @Transactional
    public void markFailed(Long rawUpdateId) {
        rawUpdateRepository.findByIdForUpdate(rawUpdateId)
                .filter(RawUpdate::canSummarize)
                .ifPresent(RawUpdate::markSummarizeFailed);
    }
}
