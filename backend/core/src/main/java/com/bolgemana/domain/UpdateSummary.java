package com.bolgemana.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "update_summaries")
public class UpdateSummary {

    public static final int TITLE_MAX_LENGTH = 500;
    public static final int CONTENT_MAX_BYTES = 65_535;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long rawUpdateId;

    @Column(nullable = false)
    private Long toolId;

    @Column(nullable = false)
    private LocalDate digestDate;

    @Column(nullable = false, length = TITLE_MAX_LENGTH)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(nullable = false, length = 500)
    private String sourceUrl;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected UpdateSummary() {
    }

    public static UpdateSummary create(RawUpdate rawUpdate, String title, String content, LocalDateTime summarizedAt, LocalDate digestDate) {
        UpdateSummary summary = new UpdateSummary();
        summary.rawUpdateId = rawUpdate.getId();
        summary.toolId = rawUpdate.getToolId();
        summary.digestDate = digestDate;
        summary.title = title;
        summary.content = content;
        summary.sourceUrl = rawUpdate.getSourceUrl();
        summary.createdAt = summarizedAt;
        return summary;
    }

    public Long getRawUpdateId() {
        return rawUpdateId;
    }

    public Long getId() {
        return id;
    }

    public Long getToolId() {
        return toolId;
    }

    public LocalDate getDigestDate() {
        return digestDate;
    }

    public String getTitle() {
        return title;
    }

    public String getContent() {
        return content;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }
}
