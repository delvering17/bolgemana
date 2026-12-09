package com.bolgemana.collector.application;

import com.bolgemana.collector.application.ToolUpdateCollectService.CollectionRun;
import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import com.bolgemana.collector.infrastructure.ChangelogClient;
import com.bolgemana.collector.infrastructure.GithubReleaseClient;
import com.bolgemana.collector.infrastructure.dto.GithubReleaseResponse;
import com.bolgemana.collector.support.fixture.GithubReleaseResponseFixture;
import com.bolgemana.collector.support.fixture.ChangelogFixture;
import com.bolgemana.collector.support.fixture.ToolFixture;
import com.bolgemana.domain.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.client.HttpClientErrorException;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ExtendWith(OutputCaptureExtension.class)
class ToolUpdateCollectServiceTest {

    @Autowired
    private ToolUpdateCollectService toolUpdateCollectService;

    @Autowired
    private ToolRepository toolRepository;

    @Autowired
    private RawUpdateRepository rawUpdateRepository;

    @Autowired
    private UpdateSummaryRepository updateSummaryRepository;

    @MockitoBean(enforceOverride = true)
    private GithubReleaseClient githubReleaseClient;

    @MockitoBean(enforceOverride = true)
    private ChangelogClient changelogClient;

    @BeforeEach
    void setUp() {
        updateSummaryRepository.deleteAllInBatch();
        rawUpdateRepository.deleteAllInBatch();
        toolRepository.deleteAllInBatch();
    }

    @Nested
    class Collect {
        @Test
        @DisplayName("이미 수집한 날짜의 변경 이력에 추가된 본문만 한 번 저장한다")
        void savesOnlyNewChangelogContent() {
            URI uri = URI.create("https://ai.google.dev/gemini-api/docs/changelog");
            toolRepository.save(Tool.create("gemini-api", "Gemini API", SourceType.HTML_CHANGELOG, uri.toString(),
                    LocalDateTime.of(2026, 12, 1, 0, 0)));
            MediaType markdown = MediaType.valueOf("text/markdown");
            given(changelogClient.get(uri, null)).willReturn(ResponseEntity.ok().eTag("\"initial\"")
                    .contentType(markdown).body(ChangelogFixture.GEMINI_INITIAL_MARKDOWN));
            given(changelogClient.get(uri, "\"initial\"")).willReturn(ResponseEntity.ok().eTag("\"revised\"")
                    .contentType(markdown).body(ChangelogFixture.GEMINI_MARKDOWN));
            given(changelogClient.get(uri, "\"revised\"")).willReturn(ResponseEntity.ok().eTag("\"same-content\"")
                    .contentType(markdown).body(ChangelogFixture.GEMINI_MARKDOWN));

            toolUpdateCollectService.collect();
            toolUpdateCollectService.collect();
            toolUpdateCollectService.collect();

            assertThat(rawUpdateRepository.findAll()).extracting(RawUpdate::getRawBody, RawUpdate::getSourceUrl)
                    .containsExactlyInAnyOrder(
                            tuple("* **Caching change**. Updated caching behavior.", uri + "#12-04-2026"),
                            tuple("* Historical change.", uri + "#11-30-2026"),
                            tuple("* **API change**. Added a feature to the API.", uri + "#12-04-2026-addendum"));
        }

        @Test
        @DisplayName("날짜별로 합쳐 저장한 기존 본문은 섹션 단위 파싱 이후에도 다시 저장하지 않는다")
        void preservesPreviouslyGroupedChangelog() {
            URI uri = URI.create("https://ai.google.dev/gemini-api/docs/changelog");
            LocalDateTime date = LocalDateTime.of(2026, 12, 4, 0, 0);
            Tool tool = toolRepository.save(Tool.create("gemini-api", "Gemini API", SourceType.HTML_CHANGELOG, uri.toString(), date));
            String body = """
                    * **Caching change**. Updated caching behavior.

                    * **API change**. Added a feature to the API.
                    """.strip();
            CollectedUpdate legacy = new CollectedUpdate("2026-12-04", "Gemini API · 2026-12-04", null, body, uri + "#12-04-2026", date);
            rawUpdateRepository.save(legacy.toRawUpdate(tool.getId(), date));
            given(changelogClient.get(uri, null)).willReturn(ResponseEntity.ok()
                    .contentType(MediaType.valueOf("text/markdown")).body(ChangelogFixture.GEMINI_MARKDOWN));

            toolUpdateCollectService.collect();

            assertThat(rawUpdateRepository.findAll()).extracting(RawUpdate::getExternalId, RawUpdate::getRawBody)
                    .containsExactlyInAnyOrder(tuple("2026-12-04", body), tuple("2026-11-30", "* Historical change."));
        }

        @Test
        @DisplayName("이미 저장된 섹션 번호와 충돌하면 다음 번호로 저장한다")
        void skipsAnOccupiedChangelogSectionNumber() {
            URI uri = URI.create("https://ai.google.dev/gemini-api/docs/changelog");
            LocalDateTime date = LocalDateTime.of(2026, 12, 4, 0, 0);
            Tool tool = toolRepository.save(Tool.create("gemini-api", "Gemini API", SourceType.HTML_CHANGELOG, uri.toString(), date));
            String title = "Gemini API · 2026-12-04";
            String firstBody = "* **Caching change**. Updated caching behavior.";
            String storedSectionBody = "* Previously collected addendum.";
            CollectedUpdate firstUpdate = new CollectedUpdate("2026-12-04", title, null, firstBody, uri + "#12-04-2026", date);
            CollectedUpdate storedSection = new CollectedUpdate("2026-12-04:section:2", title, null, storedSectionBody,
                    uri + "#12-04-2026-previous", date);
            rawUpdateRepository.saveAll(List.of(firstUpdate.toRawUpdate(tool.getId(), date), storedSection.toRawUpdate(tool.getId(), date)));
            given(changelogClient.get(uri, null)).willReturn(ResponseEntity.ok()
                    .contentType(MediaType.valueOf("text/markdown")).body(ChangelogFixture.GEMINI_MARKDOWN));

            toolUpdateCollectService.collect();

            assertThat(rawUpdateRepository.findAll()).extracting(RawUpdate::getExternalId, RawUpdate::getRawBody)
                    .containsExactlyInAnyOrder(
                            tuple("2026-12-04", firstBody),
                            tuple("2026-12-04:section:2", storedSectionBody),
                            tuple("2026-12-04:section:3", "* **API change**. Added a feature to the API."),
                            tuple("2026-11-30", "* Historical change."));
        }

        @Test
        @DisplayName("지원하지 않는 도구와 HTTP 실패를 구분하고 나머지 변경 이력을 커밋한다")
        void isolatesSourceFailure(CapturedOutput output) {
            toolRepository.save(Tool.create("unconfigured", "미지원 도구", SourceType.HTML_CHANGELOG,
                    "https://example.test/changelog", LocalDateTime.of(2026, 12, 1, 0, 0)));
            Tool github = toolRepository.save(ToolFixture.of("codex", "Codex"));
            var changelogUri = URI.create("https://ai.google.dev/gemini-api/docs/changelog");
            Tool changelog = toolRepository.save(Tool.create("gemini-api", "Gemini API", SourceType.HTML_CHANGELOG,
                    changelogUri.toString(), LocalDateTime.of(2026, 12, 1, 0, 0)));
            given(githubReleaseClient.getReleases(any(URI.class), nullable(String.class)))
                    .willThrow(new HttpClientErrorException(HttpStatus.FORBIDDEN));
            given(changelogClient.get(changelogUri, null)).willAnswer(invocation -> {
                assertThat(TransactionSynchronizationManager.getResourceMap()).isEmpty();
                return ResponseEntity.ok().eTag("\"gemini-etag\"").contentType(MediaType.valueOf("text/markdown"))
                        .body(ChangelogFixture.GEMINI_MARKDOWN);
            });

            assertThat(toolUpdateCollectService.collect()).isEqualTo(new CollectionRun(3, 2));

            assertThat(output.getOut())
                    .contains("slug=unconfigured, sourceType=HTML_CHANGELOG, code=COLLECT_UNSUPPORTED_SOURCE")
                    .contains("slug=codex, sourceType=GITHUB_RELEASES, code=COLLECT_HTTP_FAILED, httpStatus=403");
            assertThat(rawUpdateRepository.findAll())
                    .extracting(RawUpdate::getExternalId, RawUpdate::getToolId)
                    .containsExactlyInAnyOrder(
                            tuple("2026-12-04", changelog.getId()), tuple("2026-12-04:section:1", changelog.getId()),
                            tuple("2026-11-30", changelog.getId()));
            assertThat(toolRepository.findById(github.getId()).orElseThrow().getEtag()).isNull();
            assertThat(toolRepository.findById(changelog.getId()).orElseThrow().getEtag()).isEqualTo("\"gemini-etag\"");
        }

        @Test
        @DisplayName("GitHub 첫 페이지에 정식 릴리즈가 없으면 기존 수집 지점까지 다음 페이지를 읽는다")
        void collectsGithubReleasesPastPrereleases() {
            Tool tool = toolRepository.save(ToolFixture.of("codex", "Codex"));
            GithubReleaseResponse known = GithubReleaseResponseFixture.official(100L, "0.174.0");
            rawUpdateRepository.save(known.toCollectedUpdate().toRawUpdate(tool.getId(), LocalDateTime.of(2026, 12, 1, 0, 0)));
            URI firstPage = URI.create(tool.getSourceUrl() + "?per_page=30&page=1");
            URI secondPage = URI.create(tool.getSourceUrl() + "?per_page=30&page=2");
            given(githubReleaseClient.getReleases(firstPage, null)).willReturn(ResponseEntity.ok().eTag("\"first\"")
                    .header(HttpHeaders.LINK, "<" + secondPage + ">; rel=\"next\"")
                    .body(List.of(GithubReleaseResponseFixture.prerelease(102L))));
            given(githubReleaseClient.getReleases(secondPage, null)).willReturn(ResponseEntity.ok().eTag("\"second\"")
                    .header(HttpHeaders.LINK, "<" + tool.getSourceUrl() + "?per_page=30&page=3>; rel=\"next\"")
                    .body(List.of(GithubReleaseResponseFixture.official(101L, "0.175.0"), known)));

            assertThat(toolUpdateCollectService.collect()).isEqualTo(new CollectionRun(1, 0));

            assertThat(rawUpdateRepository.findAll()).extracting(RawUpdate::getExternalId)
                    .containsExactlyInAnyOrder("100", "101");
            assertThat(toolRepository.findById(tool.getId()).orElseThrow().getEtag()).isEqualTo("\"first\"");
            org.mockito.Mockito.verify(githubReleaseClient).getReleases(firstPage, null);
            org.mockito.Mockito.verify(githubReleaseClient).getReleases(secondPage, null);
            verifyNoMoreInteractions(githubReleaseClient);
        }

        @Test
        @DisplayName("활성화된 툴만 조회하여 업데이트를 수집 후 저장하고 Etag를 수정한다")
        void collect() {
            Tool activeTool = ToolFixture.of("codex", "코덱스");
            toolRepository.save(activeTool);
            Tool inactiveTool = ToolFixture.of("antigravity", "안티그래비티");
            inactiveTool.setInactive();
            toolRepository.save(inactiveTool);

            CollectedUpdate existedUpdate = GithubReleaseResponseFixture.official(123L, "New Update").toCollectedUpdate();
            rawUpdateRepository.save(existedUpdate.toRawUpdate(activeTool.getId(), LocalDateTime.now()));

            GithubReleaseResponse githubReleaseFixture = GithubReleaseResponseFixture.official();
            ResponseEntity<List<GithubReleaseResponse>> responseEntity = ResponseEntity.ok()
                    .header(HttpHeaders.ETAG, "W/\"etag-1234\"")
                    .body(List.of(githubReleaseFixture));
            given(githubReleaseClient.getReleases(any(URI.class), nullable(String.class))).willReturn(responseEntity);

            toolUpdateCollectService.collect();

            List<RawUpdate> rawUpdateList = rawUpdateRepository.findAll();
            CollectedUpdate collectedUpdate = githubReleaseFixture.toCollectedUpdate();

            assertThat(rawUpdateList)
                    .hasSize(2)
                    .extracting(
                            RawUpdate::getExternalId,
                            RawUpdate::getRawTitle,
                            RawUpdate::getRawBody,
                            RawUpdate::getSummarizeStatus
                    )
                    .containsExactlyInAnyOrder(
                            tuple(existedUpdate.externalId(), existedUpdate.title(), existedUpdate.body(), SummarizeStatus.PENDING),
                            tuple(collectedUpdate.externalId(), collectedUpdate.title(), collectedUpdate.body(), SummarizeStatus.PENDING)
                    );

            Tool tool = toolRepository.findById(activeTool.getId()).orElseThrow();
            assertThat(tool.getEtag()).isNotEqualTo(activeTool.getEtag());
            assertThat(tool.getEtag()).isEqualTo(responseEntity.getHeaders().getETag());
        }

        @Test
        @DisplayName("업데이트가 수정되지 않았으면 아무것도 저장하지 않는다")
        void notModifiedThenNothingSaved() {
            Tool tool = ToolFixture.of("codex", "코덱스");
            toolRepository.save(tool);

            ResponseEntity<List<GithubReleaseResponse>> responseEntity = ResponseEntity.status(HttpStatus.NOT_MODIFIED).build();
            given(githubReleaseClient.getReleases(any(URI.class), nullable(String.class))).willReturn(responseEntity);

            toolUpdateCollectService.collect();

            List<RawUpdate> rawUpdateList = rawUpdateRepository.findAll();
            assertThat(rawUpdateList).isEmpty();
        }

        @Test
        @DisplayName("이미 저장된 업데이트가 수집되면 제외하고 저장한다.")
        void exceptDuplicateUpdateAndSave() {
            Tool activeTool = ToolFixture.of("codex", "코덱스");
            toolRepository.save(activeTool);

            GithubReleaseResponse existedUpdate = GithubReleaseResponseFixture.official(123L, "New Update");
            rawUpdateRepository.save(existedUpdate.toCollectedUpdate().toRawUpdate(activeTool.getId(), LocalDateTime.now()));
            GithubReleaseResponse newUpdate = GithubReleaseResponseFixture.official();

            ResponseEntity<List<GithubReleaseResponse>> responseEntity = ResponseEntity.ok()
                    .header(HttpHeaders.ETAG, "W/\"etag-1234\"")
                    .body(List.of(
                            existedUpdate,
                            newUpdate
                    ));
            given(githubReleaseClient.getReleases(any(URI.class), nullable(String.class))).willReturn(responseEntity);

            toolUpdateCollectService.collect();

            List<RawUpdate> rawUpdateList = rawUpdateRepository.findAll();
            CollectedUpdate existedCollectedUpdate = existedUpdate.toCollectedUpdate();
            CollectedUpdate newCollectedUpdate = newUpdate.toCollectedUpdate();

            assertThat(rawUpdateList)
                    .hasSize(2)
                    .extracting(
                            RawUpdate::getExternalId,
                            RawUpdate::getRawTitle,
                            RawUpdate::getRawBody,
                            RawUpdate::getSummarizeStatus
                    )
                    .containsExactlyInAnyOrder(
                            tuple(existedCollectedUpdate.externalId(), existedCollectedUpdate.title(), existedCollectedUpdate.body(), SummarizeStatus.PENDING),
                            tuple(newCollectedUpdate.externalId(), newCollectedUpdate.title(), newCollectedUpdate.body(), SummarizeStatus.PENDING)
                    );
        }

    }

}
