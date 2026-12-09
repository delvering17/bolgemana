package com.bolgemana.collector.infrastructure.dto;

import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import com.bolgemana.time.KoreanTime;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

public record GithubReleaseResponse(
        Long id,
        @JsonProperty("tag_name") String tagName,
        String name,
        String body,
        @JsonProperty("html_url") String htmlUrl,
        @JsonProperty("published_at") Instant publishedAt,
        boolean draft,
        boolean prerelease
) {
    public CollectedUpdate toCollectedUpdate() {
        String title = name == null || name.isBlank() ? tagName : name;
        return new CollectedUpdate(
                String.valueOf(id),
                title,
                tagName,
                body == null ? "" : body,
                htmlUrl,
                publishedAt != null ? KoreanTime.at(publishedAt) : null
        );
    }

    public boolean isOfficial() {
        return !draft && !prerelease;
    }
}
