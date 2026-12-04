package com.bolgemana.collector.application.collector.dto;

import java.time.LocalDateTime;

public record CollectedUpdate(
        String externalId,
        String title,
        String body,
        String sourceUrl,
        LocalDateTime publishedAt
) {
    public static CollectedUpdate of(
            String externalId,
            String title,
            String body,
            String sourceUrl,
            LocalDateTime publishedAt
    ) {
        return new CollectedUpdate(
                externalId,
                title,
                body,
                sourceUrl,
                publishedAt
        );
    }
}
