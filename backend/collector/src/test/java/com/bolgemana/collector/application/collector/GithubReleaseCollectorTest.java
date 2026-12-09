package com.bolgemana.collector.application.collector;

import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import com.bolgemana.collector.application.collector.dto.UpdateCollectResult;
import com.bolgemana.collector.infrastructure.GithubReleaseClient;
import com.bolgemana.collector.infrastructure.dto.GithubReleaseResponse;
import com.bolgemana.collector.support.fixture.GithubReleaseResponseFixture;
import com.bolgemana.collector.support.fixture.ToolFixture;
import com.bolgemana.domain.RawUpdateRepository;
import com.bolgemana.domain.Tool;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.net.URI;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class GithubReleaseCollectorTest {

    @Mock
    private GithubReleaseClient client;

    @Mock
    private RawUpdateRepository updates;

    @Test
    @DisplayName("수집 시작일 설정은 기존 ETag를 쓰지 않고 한국 공개일 이전 릴리즈를 제외한다")
    void limitsCollectionToTheConfiguredPublicationDate() {
        Tool tool = ToolFixture.of("codex", "Codex");
        tool.updateEtag("\"previous\"");
        URI uri = URI.create(tool.getSourceUrl() + "?per_page=30&page=1");
        GithubReleaseResponse before = release(101L, Instant.parse("2026-12-01T14:59:59Z"));
        GithubReleaseResponse matching = release(102L, Instant.parse("2026-12-01T15:00:00Z"));
        GithubReleaseResponse unknown = release(103L, null);
        given(client.getReleases(uri, null)).willReturn(ResponseEntity.ok().eTag("\"current\"")
                .body(List.of(before, matching, unknown)));

        UpdateCollectResult result = new GithubReleaseCollector(client, updates, new CollectionStartDate("2026-12-02")).execute(tool);

        assertThat(result.updates()).extracting(CollectedUpdate::externalId).containsExactly("102");
        assertThat(result.newEtag()).isNull();
    }

    @Test
    @DisplayName("릴리즈 이름이 없으면 태그를 쓰고 본문이 없으면 빈 문자열로 수집한다")
    void collectsReleasesWithMissingNamesOrBodies() {
        Tool tool = ToolFixture.of("codex", "Codex");
        URI uri = URI.create(tool.getSourceUrl() + "?per_page=30&page=1");
        GithubReleaseResponse untitled = GithubReleaseResponseFixture.withoutName(101L, "rust-v0.175.0");
        GithubReleaseResponse withoutNotes = GithubReleaseResponseFixture.withoutBody(102L);
        given(client.getReleases(uri, null)).willReturn(ResponseEntity.ok(List.of(untitled, withoutNotes)));

        UpdateCollectResult result = new GithubReleaseCollector(client, updates, new CollectionStartDate("")).execute(tool);

        assertThat(result.updates()).extracting(CollectedUpdate::title, CollectedUpdate::body)
                .containsExactly(tuple(untitled.tagName(), untitled.body()), tuple(withoutNotes.name(), ""));
    }

    private static GithubReleaseResponse release(Long id, Instant publishedAt) {
        return new GithubReleaseResponse(id, "v1", "Release", "New feature", "https://example.test/release",
                publishedAt, false, false);
    }
}
