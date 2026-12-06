package com.bolgemana.domain;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "tools")
public class Tool {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String slug;

    private String displayName;

    @Enumerated(EnumType.STRING)
    private SourceType sourceType;

    private String sourceUrl;

    private String etag;

    @Column(name = "is_active")
    private boolean active;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    public Tool() {
    }

    public static Tool create(
            String slug,
            String displayName,
            SourceType sourceType,
            String sourceUrl,
            LocalDateTime createdAt
    ) {
        Tool tool = new Tool();
        tool.slug = slug;
        tool.displayName = displayName;
        tool.sourceType = sourceType;
        tool.sourceUrl = sourceUrl;
        tool.active = true;
        tool.createdAt = createdAt;
        tool.updatedAt = createdAt;

        return tool;
    }

    public void setActive() {
        this.active = true;
    }

    public void setInactive() {
        this.active = false;
    }

    public Long getId() {
        return id;
    }

    public String getSlug() {
        return slug;
    }

    public boolean isActive() {
        return active;
    }

    public String getDisplayName() {
        return displayName;
    }

    public SourceType getSourceType() {
        return sourceType;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public String getEtag() {
        return etag;
    }

    public void updateEtag(String newEtag) {
        this.etag = newEtag;
    }
}
