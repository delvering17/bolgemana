package com.bolgemana.collector.application.collector;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Optional;

final class ChangelogDate {

    private static final DateTimeFormatter ENGLISH_DATE = DateTimeFormatter.ofPattern("MMMM d, uuuu", Locale.ENGLISH);

    private ChangelogDate() {
    }

    static Optional<LocalDate> parse(String value) {
        try {
            return Optional.of(LocalDate.parse(value.strip(), ENGLISH_DATE));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }
}
