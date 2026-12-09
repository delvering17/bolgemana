package com.bolgemana.domain;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "raw_updates")
public class RawUpdate {

    public static final int MAX_SUMMARIZE_FAILURES = 3;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long toolId;

    private String externalId;

    private String contentHash;

    private String rawTitle;

    @Column(length = 500)
    private String releaseVersion;

    private String rawBody;

    private String sourceUrl;

    private LocalDateTime publishedAt;

    private LocalDateTime collectedAt;

    @Enumerated(EnumType.STRING)
    private SummarizeStatus summarizeStatus;

    private int retryCount;

    protected RawUpdate() {
    }

    public static RawUpdate create(
            Long toolId,
            String externalId,
            String contentHash,
            String rawTitle,
            String releaseVersion,
            String rawBody,
            String sourceUrl,
            LocalDateTime publishedAt,
            LocalDateTime collectedAt
    ) {
        RawUpdate rawUpdate = new RawUpdate();
        rawUpdate.toolId = toolId;
        rawUpdate.externalId = externalId;
        rawUpdate.contentHash = contentHash;
        rawUpdate.rawTitle = rawTitle;
        rawUpdate.releaseVersion = releaseVersion;
        rawUpdate.rawBody = rawBody;
        rawUpdate.sourceUrl = sourceUrl;
        rawUpdate.publishedAt = publishedAt;
        rawUpdate.collectedAt = collectedAt;
        rawUpdate.summarizeStatus = SummarizeStatus.PENDING;
        rawUpdate.retryCount = 0;

        return rawUpdate;
    }

    public boolean canSummarize() {
        return summarizeStatus == SummarizeStatus.PENDING
                || (summarizeStatus == SummarizeStatus.FAILED && retryCount < MAX_SUMMARIZE_FAILURES);
    }

    public boolean startSummarizing() {
        if (!canSummarize()) {
            return false;
        }
        summarizeStatus = SummarizeStatus.SUMMARIZING;
        return true;
    }

    public void markSummaryInputTooLong() {
        requireSummarizing();
        summarizeStatus = SummarizeStatus.INPUT_TOO_LONG;
    }

    public void markPendingForManualRetry() {
        if (summarizeStatus != SummarizeStatus.SUMMARIZING
                && summarizeStatus != SummarizeStatus.INPUT_TOO_LONG
                && summarizeStatus != SummarizeStatus.SAVE_FAILED) {
            throw new IllegalStateException("요약 재실행 대상이 아닙니다. rawUpdateId=%s, currentStatus=%s, allowedStatuses=[%s, %s, %s]"
                    .formatted(id, summarizeStatus, SummarizeStatus.SUMMARIZING,
                            SummarizeStatus.INPUT_TOO_LONG, SummarizeStatus.SAVE_FAILED));
        }
        summarizeStatus = SummarizeStatus.PENDING;
    }

    public void markSummarized() {
        requireSummarizing();
        summarizeStatus = SummarizeStatus.DONE;
    }

    public void markSummarizeFailed() {
        requireSummarizing();
        summarizeStatus = SummarizeStatus.FAILED;
        retryCount++;
    }

    public void markSummarySaveFailed() {
        requireSummarizing();
        summarizeStatus = SummarizeStatus.SAVE_FAILED;
    }

    private void requireSummarizing() {
        if (summarizeStatus != SummarizeStatus.SUMMARIZING) {
            throw new IllegalStateException("요약 작업을 선점하지 않았습니다. rawUpdateId=%s, currentStatus=%s, expectedStatus=%s"
                    .formatted(id, summarizeStatus, SummarizeStatus.SUMMARIZING));
        }
    }

    public Long getId() {
        return id;
    }

    public Long getToolId() {
        return toolId;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public String getRawBody() {
        return rawBody;
    }

    public String getRawTitle() {
        return rawTitle;
    }

    public String getReleaseVersion() {
        return releaseVersion;
    }

    public String getExternalId() {
        return externalId;
    }

    public SummarizeStatus getSummarizeStatus() {
        return summarizeStatus;
    }

    public int getRetryCount() {
        return retryCount;
    }
}
