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
