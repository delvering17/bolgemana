package com.bolgemana.collector.application.summarizer;

import com.bolgemana.collector.application.summarizer.dto.SummarizeResult;
import com.bolgemana.collector.support.error.SummarizeException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.core.io.ClassPathResource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ReleaseNoteSummarizerTest {

    private ReleaseNoteSummarizer summarizer;

    @Mock
    private ChatModel chatModel;

    @BeforeEach
    void setUp() {
        given(chatModel.getOptions()).willReturn(OpenAiChatOptions.builder().model("gpt-4o-mini").maxRetries(0).build());
        summarizer = new ReleaseNoteSummarizer(
                ChatClient.builder(chatModel),
                new ClassPathResource("prompts/release-note-summary-prompt.st"),
                new ClassPathResource("prompts/release-note-summary-user-prompt.st"));
    }

    @Nested
    class Summarize {

        @Test
        @DisplayName("태그와 긴 원문 전문을 한 번 전달하고 구조화된 응답을 읽는다")
        void sendsFullReleaseNotesAndReadsResult() {
            String title = "0.174.0";
            String version = "rust-v0.174.0";
            String body = "- Updated inline code {value}.\n".repeat(1500) + "- Fixed the last change.";
            given(chatModel.call(any(Prompt.class))).willReturn(response("""
                    {"title":"rust-v0.174.0 - 오류 수정","content":"- 오류를 수정했다."}
                    """, FinishReasonCategory.COMPLETED));

            SummarizeResult result = summarizer.summarize(title, version, body);

            assertThat(result).isEqualTo(new SummarizeResult("rust-v0.174.0 - 오류 수정", "- 오류를 수정했다."));
            var prompt = ArgumentCaptor.forClass(Prompt.class);
            verify(chatModel).call(prompt.capture());
            assertThat(prompt.getValue().getUserMessage().getText())
                    .contains("릴리즈 제목\n" + title, "공식 릴리즈 버전\n" + version, "릴리즈 노트 원문\n" + body);
            assertThat(prompt.getValue().getOptions()).isInstanceOfSatisfying(OpenAiChatOptions.class, options -> {
                assertThat(options.getModel()).isEqualTo("gpt-4o-mini");
                assertThat(options.getMaxRetries()).isZero();
                assertThat(options.getOutputSchema()).contains("title", "content");
            });
        }

        @Test
        @DisplayName("JSON이 중간에서 끊기면 출력 한도 오류로 보고한다")
        void reportsOutputLimitBeforeParsing() {
            given(chatModel.call(any(Prompt.class)))
                    .willReturn(response("{\"title\":\"", FinishReasonCategory.TRUNCATED));

            assertThatThrownBy(() -> summarizer.summarize("Release", null, "본문"))
                    .isInstanceOf(SummarizeException.class)
                    .hasMessageContaining("출력 토큰 한도");
            verify(chatModel).call(any(Prompt.class));
        }

        @Test
        @DisplayName("완료된 응답도 JSON 형식이 잘못되면 원인을 보존한다")
        void rejectsMalformedJson() {
            given(chatModel.call(any(Prompt.class)))
                    .willReturn(response("{\"title\":\"", FinishReasonCategory.COMPLETED));

            assertThatThrownBy(() -> summarizer.summarize("Release", null, "본문"))
                    .isInstanceOf(SummarizeException.class)
                    .hasMessageContaining("JSON")
                    .hasCauseInstanceOf(tools.jackson.core.JacksonException.class);
        }
    }

    private static ChatResponse response(String content, FinishReasonCategory finishReason) {
        ChatGenerationMetadata metadata = ChatGenerationMetadata.builder().finishReasonCategory(finishReason).build();
        return new ChatResponse(List.of(new Generation(new AssistantMessage(content), metadata)));
    }
}
