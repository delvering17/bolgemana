package com.bolgemana.collector.application.collector.dto;

import com.bolgemana.domain.RawUpdate;
import com.bolgemana.support.hash.Sha256;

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
                contentHash(),
                title(),
                releaseVersion(),
                body(),
                sourceUrl(),
                publishedAt(),
                collectedAt
        );
    }

    private String contentHash() {
        String content = trimmedOrEmpty(title) + "\n" + trimmedOrEmpty(body);
        return Sha256.hexOfUtf8(content);
    }

    private static String trimmedOrEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
