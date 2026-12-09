package com.bolgemana.collector.application.collector.dto;

import com.bolgemana.domain.RawUpdate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CollectedUpdateTest {

    @Test
    @DisplayName("공백과 누락된 필드가 있는 업데이트도 기존 수집 해시와 호환된다")
    void preservesStoredHashFormat() {
        RawUpdate padded = rawUpdate("\t볼게많아 ", " 업데이트\r\n");
        RawUpdate untitled = rawUpdate(null, "업데이트");
        RawUpdate unicodeSpaces = rawUpdate("\u2003제목\u2003", null);

        assertThat(List.of(padded, untitled, unicodeSpaces)).extracting("contentHash")
                .containsExactly(
                        "147814433b1fda72751597a8804253475b44c3e5ec7b9ef2b9e808b69f15615f",
                        "5b6dc32e7da92b7133849006f29e5d4994f5aeea3e7d289b82b3a62e4d0a7063",
                        "be44d58a7d184c3ac973b3db43cc9c3588bcbbd674b83a5527e2b160cbaa490b");
    }

    private static RawUpdate rawUpdate(String title, String body) {
        LocalDateTime collectedAt = LocalDateTime.of(2026, 12, 2, 0, 0);
        CollectedUpdate update = new CollectedUpdate("123", title, "v1.2", body,
                "https://example.test/releases/123", collectedAt);
        return update.toRawUpdate(1L, collectedAt);
    }
}
