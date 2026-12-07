package com.bolgemana.collector.application;

import com.bolgemana.collector.infrastructure.GithubReleaseClient;
import com.bolgemana.collector.infrastructure.dto.GithubReleaseResponse;
import com.bolgemana.collector.support.fixture.GithubReleaseResponseFixture;
import com.bolgemana.collector.support.fixture.ToolFixture;
import com.bolgemana.domain.RawUpdate;
import com.bolgemana.domain.RawUpdateRepository;
import com.bolgemana.domain.SourceType;
import com.bolgemana.domain.SummarizeStatus;
import com.bolgemana.domain.Tool;
import com.bolgemana.domain.ToolRepository;
import com.bolgemana.domain.UpdateSummary;
import com.bolgemana.domain.UpdateSummaryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class ToolUpdateFacadeTest {

    @Autowired
    private ToolUpdateFacade facade;

    @Autowired
    private ToolRepository toolRepository;

    @Autowired
    private RawUpdateRepository rawUpdateRepository;

    @Autowired
    private UpdateSummaryRepository updateSummaryRepository;

    @MockitoBean(enforceOverride = true)
    private GithubReleaseClient githubReleaseClient;

    @MockitoBean(enforceOverride = true)
    private ChatModel chatModel;

    @BeforeEach
    void clearDatabase() {
        updateSummaryRepository.deleteAllInBatch();
        rawUpdateRepository.deleteAllInBatch();
        toolRepository.deleteAllInBatch();
    }

    @Nested
    class Run {

        @Test
        @DisplayName("GitHub 릴리즈를 수집하고 프롬프트와 응답 변환을 거쳐 DB에 저장한다")
        void collectsSummarizesAndStoresGithubRelease() {
            toolRepository.save(ToolFixture.of("codex", "Codex"));
            toolRepository.save(Tool.create("unsupported-html", "Unsupported", SourceType.HTML_CHANGELOG,
                    "https://example.test/changelog", LocalDateTime.of(2026, 12, 1, 10, 0)));
            GithubReleaseResponse release = GithubReleaseResponseFixture.official();
            given(githubReleaseClient.getReleases(any(URI.class), isNull()))
                    .willReturn(ResponseEntity.ok(List.of(release)));
            given(chatModel.getOptions()).willReturn(OpenAiChatOptions.builder().model("gpt-4o-mini").build());
            ChatGenerationMetadata metadata = ChatGenerationMetadata.builder()
                    .finishReasonCategory(FinishReasonCategory.COMPLETED).build();
            var reply = new AssistantMessage("""
                    {"title":"rust-v0.174.0 - 신규 기능","content":"- 신규 기능을 추가했다."}
                    """);
            given(chatModel.call(any(Prompt.class))).willReturn(new ChatResponse(List.of(new Generation(reply, metadata))));

            facade.run();
            facade.run();

            var prompt = ArgumentCaptor.forClass(Prompt.class);
            verify(chatModel).call(prompt.capture());
            assertThat(prompt.getValue().getUserMessage().getText()).contains(release.tagName(), release.body());
            List<RawUpdate> raws = rawUpdateRepository.findAll();
            assertThat(raws).singleElement().satisfies(raw -> {
                assertThat(raw.getReleaseVersion()).isEqualTo(release.tagName());
                assertThat(raw.getSummarizeStatus()).isEqualTo(SummarizeStatus.DONE);
            });
            assertThat(updateSummaryRepository.findAll())
                    .extracting(UpdateSummary::getRawUpdateId, UpdateSummary::getTitle, UpdateSummary::getContent)
                    .containsExactly(tuple(raws.getFirst().getId(), "rust-v0.174.0 - 신규 기능", "- 신규 기능을 추가했다."));
        }
    }
}
