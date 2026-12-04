package com.bolgemana.collector.application;

import com.bolgemana.collector.application.collector.GithubReleaseCollector;
import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import com.bolgemana.collector.application.collector.dto.UpdateCollectResult;
import com.bolgemana.domain.*;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class ToolUpdateCollectServiceTest {

    @Autowired
    private ToolUpdateCollectService toolUpdateCollectService;

    @Autowired
    private ToolRepository toolRepository;

    @Autowired
    private RawUpdateRepository rawUpdateRepository;

    @MockitoBean
    private GithubReleaseCollector githubReleaseCollector;

    @BeforeEach
    void setUp() {
        toolRepository.deleteAllInBatch();
        toolRepository.save(createTool());
        rawUpdateRepository.deleteAllInBatch();
    }

    @Test
    @DisplayName("활성화된 툴만 조회하여 업데이트를 수집 후 저장한다")
    void collect() {
        UpdateCollectResult updateCollectResult = createUpdateCollectResult();
        given(githubReleaseCollector.support(any(Tool.class))).willReturn(true);
        given(githubReleaseCollector.execute()).willReturn(updateCollectResult);

        toolUpdateCollectService.collect();

        List<RawUpdate> rawUpdateList = rawUpdateRepository.findAll();

        CollectedUpdate expectedUpdate = updateCollectResult.collectedUpdateList().getFirst();
        Assertions.assertThat(rawUpdateList)
                .hasSize(updateCollectResult.collectedUpdateList().size())
                .extracting(
                        RawUpdate::getExternalId,
                        RawUpdate::getRawTitle,
                        RawUpdate::getRawBody,
                        RawUpdate::getSummarizeStatus
                )
                .containsExactly(
                        tuple(expectedUpdate.externalId(), expectedUpdate.title(), expectedUpdate.body(), SummarizeStatus.PENDING)
                );
    }

    private Tool createTool() {
        return Tool.create(
                "CODEX",
                "코덱스",
                SourceType.GITHUB_RELEASES,
                "https://api.github.com/repos/openai/codex/releases",
                LocalDateTime.now()
        );
    }

    private static UpdateCollectResult createUpdateCollectResult() {
        return UpdateCollectResult.of("asdf", List.of(createCollectedUpdate()));
    }

    private static CollectedUpdate createCollectedUpdate() {
        return CollectedUpdate.of(UUID.randomUUID().toString(), "업데이트!", "업데이트 되었습니다.", "https://www.abc.com", LocalDateTime.now());
    }

}