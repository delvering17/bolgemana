package com.bolgemana.collector.application.collector.dto;

import com.bolgemana.collector.support.util.HashUtils;
import com.bolgemana.domain.RawUpdate;

import java.time.LocalDateTime;

public record CollectedUpdate(
        String externalId,
        String title,
        String releaseVersion,
        String body,
        String sourceUrl,
        LocalDateTime publishedAt
) {
    public static CollectedUpdate of(
            String externalId,
            String title,
            String releaseVersion,
            String body,
            String sourceUrl,
            LocalDateTime publishedAt
    ) {
        return new CollectedUpdate(
                externalId,
                title,
                releaseVersion,
                body,
                sourceUrl,
                publishedAt
        );
    }

    public RawUpdate toRawUpdate(Long toolId, LocalDateTime collectedAt) {
        return RawUpdate.create(
                toolId,
                externalId(),
                HashUtils.sha256(title(), body()),
                title(),
                releaseVersion(),
                body(),
                sourceUrl(),
                publishedAt(),
                collectedAt
        );
    }
}
