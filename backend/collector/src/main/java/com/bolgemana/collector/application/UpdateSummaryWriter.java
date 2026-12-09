package com.bolgemana.collector.application;

import com.bolgemana.domain.RawUpdate;
import com.bolgemana.domain.RawUpdateRepository;
import com.bolgemana.domain.SummarizeStatus;
import com.bolgemana.domain.UpdateSummary;
import com.bolgemana.domain.UpdateSummaryRepository;
import com.bolgemana.time.DigestCalendar;
import com.bolgemana.time.KoreanTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Component
class UpdateSummaryWriter {

    private final RawUpdateRepository rawUpdateRepository;
    private final UpdateSummaryRepository updateSummaryRepository;
    private final DigestCalendar digestCalendar;

    UpdateSummaryWriter(RawUpdateRepository rawUpdateRepository, UpdateSummaryRepository updateSummaryRepository,
                        @Value(DigestCalendar.CRON_PROPERTY) String digestCron) {
        this.rawUpdateRepository = rawUpdateRepository;
        this.updateSummaryRepository = updateSummaryRepository;
        this.digestCalendar = new DigestCalendar(digestCron);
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
    public void save(Long rawUpdateId, NormalizedSummary summary) {
        RawUpdate rawUpdate = findByIdForUpdate(rawUpdateId);
        if (rawUpdate.getSummarizeStatus() == SummarizeStatus.DONE
                && updateSummaryRepository.existsByRawUpdateId(rawUpdateId)) {
            return;
        }
        updateSummaryRepository.lockIssueAssignment();
        LocalDateTime summarizedAt = KoreanTime.now();
        rawUpdate.markSummarized();
        updateSummaryRepository.save(UpdateSummary.create(rawUpdate, summary.title(), summary.content(),
                summarizedAt, digestCalendar.issueDate(summarizedAt)));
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
        findByIdForUpdate(rawUpdateId).markPendingForManualRetry();
    }

    private RawUpdate findByIdForUpdate(Long rawUpdateId) {
        return rawUpdateRepository.findByIdForUpdate(rawUpdateId)
                .orElseThrow(() -> new IllegalStateException("원본 업데이트가 없습니다. rawUpdateId=" + rawUpdateId));
    }
}
