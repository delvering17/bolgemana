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
        return CollectedUpdate.of(
                String.valueOf(id),
                resolvedTitle(),
                tagName,
                resolvedBody(),
                htmlUrl,
                publishedAt != null ? KoreanTime.at(publishedAt) : null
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
