package com.bolgemana.collector.infrastructure.dto;

import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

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
        return CollectedUpdate.of(
                String.valueOf(id),
                resolvedTitle(),
                tagName,
                resolvedBody(),
                htmlUrl,
                publishedAt != null ? LocalDateTime.ofInstant(publishedAt, ZoneId.of("Asia/Seoul")) : null
        );
    }

    public boolean isOfficial() {
        return !draft && !prerelease;
    }

    public String resolvedTitle() {
        return (name != null && !name.isBlank()) ? name : tagName;
    }

    public String resolvedBody() {
        return body != null ? body : "";
    }


}
