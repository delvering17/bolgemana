package com.bolgemana.collector.application.collector;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Component
final class CollectionStartDate {

    private final @Nullable LocalDate date;

    CollectionStartDate(@Value("${bolgemana.collector.changelog-since:}") String configuredDate) {
        date = configuredDate.isBlank() ? null : LocalDate.parse(configuredDate);
    }

    boolean includes(@Nullable LocalDate publicationDate) {
        return date == null || (publicationDate != null && !publicationDate.isBefore(date));
    }

    boolean includes(@Nullable LocalDateTime publicationTime) {
        LocalDate publicationDate = publicationTime == null ? null : publicationTime.toLocalDate();
        return includes(publicationDate);
    }

    @Nullable String etagWithoutStartDate(@Nullable String etag) {
        return date == null ? etag : null;
    }
}
