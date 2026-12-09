package com.bolgemana.collector.application.collector.dto;

import java.time.LocalDate;

public record ChangelogSection(LocalDate date, String title, String body, String sourceUrl) {

    public CollectedUpdate toCollectedUpdate(String externalId, String addedLines) {
        return new CollectedUpdate(externalId, title, null, addedLines, sourceUrl, date.atStartOfDay());
    }
}
