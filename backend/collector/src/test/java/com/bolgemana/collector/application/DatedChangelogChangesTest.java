package com.bolgemana.collector.application;

import com.bolgemana.collector.application.collector.dto.ChangelogSection;
import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import com.bolgemana.domain.RawUpdate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DatedChangelogChangesTest {

    @Test
    @DisplayName("같은 날짜의 중복 줄은 저장된 횟수만큼 제외하고 추가된 줄의 들여쓰기를 유지한다")
    void matchesStoredOccurrencesAcrossSections() {
        LocalDate date = LocalDate.of(2026, 12, 4);
        String url = "https://example.test/changelog";
        RawUpdate stored = new CollectedUpdate(date.toString(), "원제", null, " change\nchange ", url, date.atStartOfDay())
                .toRawUpdate(1L, date.atStartOfDay());
        ChangelogSection first = new ChangelogSection(date, "첫 섹션", "change", url + "#first");
        ChangelogSection second = new ChangelogSection(date, "다음 섹션", "  change\n\n    change", url + "#second");

        assertThat(DatedChangelogChanges.findNewUpdates(List.of(first, second), List.of(stored)))
                .containsExactly(new CollectedUpdate("2026-12-04:section:1", "다음 섹션", null,
                        "    change", url + "#second", date.atStartOfDay()));
    }
}
