package com.bolgemana.collector.application.collector;

import com.bolgemana.collector.application.collector.dto.ChangelogSection;
import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import com.bolgemana.collector.application.collector.dto.UpdateCollectResult;
import com.bolgemana.collector.infrastructure.ChangelogClient;
import com.bolgemana.collector.support.error.CollectException;
import com.bolgemana.collector.support.fixture.ChangelogFixture;
import com.bolgemana.domain.SourceType;
import com.bolgemana.domain.Tool;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class HtmlChangelogCollectorTest {

    private static final LocalDateTime DATE = LocalDateTime.of(2026, 12, 4, 0, 0);

    @Mock
    private ChangelogClient client;

    @Nested
    class Parse {

        @Test
        @DisplayName("Antigravity의 같은 버전도 제품별 항목 ID로 구분한다")
        void keepsProductSpecificReleases() {
            var url = URI.create("https://antigravity.google/docs/changelog/");
            given(client.get(url, null)).willReturn(ResponseEntity.ok().contentType(MediaType.TEXT_HTML)
                    .body(ChangelogFixture.ANTIGRAVITY_HTML));
            List<CollectedUpdate> entries = new HtmlChangelogCollector(client, new CollectionStartDate(""))
                    .execute(tool("antigravity", "Antigravity", url)).updates();
            assertThat(entries).extracting(CollectedUpdate::externalId, CollectedUpdate::releaseVersion,
                            CollectedUpdate::publishedAt, CollectedUpdate::sourceUrl)
                    .containsExactly(
                            tuple("rel-app-1.2.0", "v1.2.0", DATE.minusDays(1), "https://antigravity.google/releases?tab=app&version=1.2.0"),
                            tuple("rel-cli-1.2.0", "v1.2.0", DATE, "https://antigravity.google/releases?tab=cli&version=1.2.0"));
            assertThat(entries.getFirst().body()).contains("Added a shortcut.");
        }

        @Test
        @DisplayName("Gemini의 같은 날짜에 여러 섹션이 있으면 본문과 앵커를 각각 유지한다")
        void collectsDatedGeminiMarkdown() {
            var url = URI.create("https://ai.google.dev/gemini-api/docs/changelog");
            given(client.get(url, null)).willReturn(ResponseEntity.ok().contentType(MediaType.valueOf("text/markdown"))
                    .body(ChangelogFixture.GEMINI_MARKDOWN));
            UpdateCollectResult collected = new HtmlChangelogCollector(client, new CollectionStartDate("2026-12-04"))
                    .execute(tool("gemini-api", "Gemini API", url));
            assertThat(collected.changelogSections()).extracting(ChangelogSection::date, ChangelogSection::sourceUrl, ChangelogSection::body)
                    .containsExactly(
                            tuple(DATE.toLocalDate(), url + "#12-04-2026", "* **Caching change**. Updated caching behavior."),
                            tuple(DATE.toLocalDate(), url + "#12-04-2026-addendum", "* **API change**. Added a feature to the API."));
        }

        @Test
        @DisplayName("Claude Platform HTML의 날짜별 제목과 별도 본문을 추출한다")
        void collectsClaudeHtml() {
            var url = URI.create("https://platform.claude.com/docs/en/release-notes/overview");
            given(client.get(url, null)).willReturn(ResponseEntity.ok().contentType(MediaType.TEXT_HTML)
                    .body(ChangelogFixture.CLAUDE_HTML));
            List<ChangelogSection> entries = new HtmlChangelogCollector(client, new CollectionStartDate(""))
                    .execute(tool("claude-platform", "Claude Platform", url)).changelogSections();
            assertThat(entries).extracting(ChangelogSection::date, ChangelogSection::body)
                    .containsExactly(tuple(DATE.toLocalDate(), "API feature released."),
                            tuple(DATE.toLocalDate().minusDays(1), "New configuration option."));
        }

        @Test
        @DisplayName("업데이트 구조가 바뀌면 빈 응답으로 성공 처리하지 않는다")
        void failsWhenNoEntriesCanBeParsed() {
            var url = URI.create("https://aistudio.google.com/docs/changelog");
            given(client.get(url, null)).willReturn(ResponseEntity.ok().body("Maintenance page"));
            assertThatThrownBy(() -> new HtmlChangelogCollector(client, new CollectionStartDate(""))
                    .execute(tool("gemini-api", "Gemini API", url)))
                    .isInstanceOf(CollectException.class).hasMessageContaining("항목을 찾지 못했습니다");
        }
    }

    private static Tool tool(String slug, String name, URI uri) {
        return Tool.create(slug, name, SourceType.HTML_CHANGELOG, uri.toString(), DATE);
    }
}
