package com.bolgemana.collector.application;

import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import com.bolgemana.collector.infrastructure.GithubReleaseClient;
import com.bolgemana.collector.infrastructure.dto.GithubReleaseResponse;
import com.bolgemana.collector.support.fixture.GithubReleaseResponseFixture;
import com.bolgemana.collector.support.fixture.ToolFixture;
import com.bolgemana.domain.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.BDDMockito.given;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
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

    @BeforeEach
    void setUp() {
        updateSummaryRepository.deleteAllInBatch();
        rawUpdateRepository.deleteAllInBatch();
        toolRepository.deleteAllInBatch();
    }

    @Nested
    class Collect {
        @Test
        @DisplayName("활성화된 툴만 조회하여 업데이트를 수집 후 저장하고 Etag를 수정한다")
        void collect() {
            // given
            Tool activeTool = ToolFixture.of("codex", "코덱스");
            toolRepository.save(activeTool);
            Tool inactiveTool = ToolFixture.inactiveTool("antigravity", "안티그래비티");
            inactiveTool.setInactive();
            toolRepository.save(inactiveTool);

            CollectedUpdate existedUpdate = GithubReleaseResponseFixture.official(123L, "New Update").toCollectedUpdate();
            rawUpdateRepository.save(existedUpdate.toRawUpdate(activeTool.getId(), LocalDateTime.now()));

            var githubReleaseFixture = GithubReleaseResponseFixture.official();
            ResponseEntity<List<GithubReleaseResponse>> responseEntity = ResponseEntity.ok()
                    .header(HttpHeaders.ETAG, "W/\"etag-1234\"")
                    .body(List.of(githubReleaseFixture));
            given(githubReleaseClient.getReleases(any(URI.class), nullable(String.class))).willReturn(responseEntity);

            // when
            toolUpdateCollectService.collect();

            // then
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
            // given
            Tool tool = ToolFixture.of("codex", "코덱스");
            toolRepository.save(tool);

            ResponseEntity<List<GithubReleaseResponse>> responseEntity = ResponseEntity.status(HttpStatus.NOT_MODIFIED).build();
            given(githubReleaseClient.getReleases(any(URI.class), nullable(String.class))).willReturn(responseEntity);

            // when
            toolUpdateCollectService.collect();

            // then
            List<RawUpdate> rawUpdateList = rawUpdateRepository.findAll();
            assertThat(rawUpdateList).isEmpty();
        }

        @Test
        @DisplayName("이미 저장된 업데이트가 수집되면 제외하고 저장한다.")
        void exceptDuplicateUpdateAndSave() {
            // given
            Tool activeTool = ToolFixture.of("codex", "코덱스");
            toolRepository.save(activeTool);

            GithubReleaseResponse existedUpdate = GithubReleaseResponseFixture.official(123L, "New Update");
            rawUpdateRepository.save(existedUpdate.toCollectedUpdate().toRawUpdate(activeTool.getId(), LocalDateTime.now()));
            var newUpdate = GithubReleaseResponseFixture.official();

            ResponseEntity<List<GithubReleaseResponse>> responseEntity = ResponseEntity.ok()
                    .header(HttpHeaders.ETAG, "W/\"etag-1234\"")
                    .body(List.of(
                            existedUpdate,
                            newUpdate
                    ));
            given(githubReleaseClient.getReleases(any(URI.class), nullable(String.class))).willReturn(responseEntity);

            // when
            toolUpdateCollectService.collect();

            // then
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
