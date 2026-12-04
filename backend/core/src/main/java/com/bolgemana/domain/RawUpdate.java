package com.bolgemana.domain;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "raw_updates")
public class RawUpdate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long toolId;

    private String externalId;

    private String contentHash;

    private String rawTitle;

    private String rawBody;

    private String sourceUrl;

    private LocalDateTime publishedAt;

    private LocalDateTime collectedAt;

    @Enumerated(EnumType.STRING)
    private SummarizeStatus summarizeStatus;

    private int retryCount;

    public RawUpdate() {
    }

    public static RawUpdate create(
            Long toolId,
            String externalId,
            String contentHash,
            String rawTitle,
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
        rawUpdate.rawBody = rawBody;
        rawUpdate.sourceUrl = sourceUrl;
        rawUpdate.publishedAt = publishedAt;
        rawUpdate.collectedAt = collectedAt;
        rawUpdate.summarizeStatus = SummarizeStatus.PENDING;
        rawUpdate.retryCount = 0;

        return rawUpdate;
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

    public String getContentHash() {
        return contentHash;
    }

    public String getExternalId() {
        return externalId;
    }

    public SummarizeStatus getSummarizeStatus() {
        return summarizeStatus;
    }
}
