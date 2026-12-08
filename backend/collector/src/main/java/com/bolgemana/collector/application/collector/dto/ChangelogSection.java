package com.bolgemana.collector.application.collector.dto;

import java.time.LocalDate;

public record ChangelogSection(LocalDate date, String title, String body, String sourceUrl) {
}
