package com.bolgemana.time;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class KoreanTimeTest {

    @Test
    @DisplayName("한국 시각 자정에 날짜가 바뀐다")
    void convertsKoreanMidnight() {
        var midnight = Instant.parse("2026-12-01T15:00:00Z");

        assertThat(KoreanTime.at(midnight.minusSeconds(1))).isEqualTo(LocalDateTime.of(2026, 12, 1, 23, 59, 59));
        assertThat(KoreanTime.at(midnight)).isEqualTo(LocalDateTime.of(2026, 12, 2, 0, 0));
    }
}
