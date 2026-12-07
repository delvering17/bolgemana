package com.bolgemana.collector.application.summarizer;

import com.bolgemana.collector.application.summarizer.dto.SummarizeResult;
import com.bolgemana.collector.support.error.SummarizeException;
import com.openai.errors.OpenAIServiceException;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;

@Component
public class ReleaseNoteSummarizer implements UpdateSummarizer {

    private final ChatClient chatClient;
    private final Resource userPrompt;
    private final BeanOutputConverter<SummarizeResult> outputConverter =
            new BeanOutputConverter<>(SummarizeResult.class);

    public ReleaseNoteSummarizer(
            ChatClient.Builder chatClientBuilder,
            @Value("classpath:/prompts/release-note-summary-prompt.st") Resource systemPrompt,
            @Value("classpath:/prompts/release-note-summary-user-prompt.st") Resource userPrompt
    ) {
        this.chatClient = chatClientBuilder
                .defaultSystem(systemPrompt)
                .defaultOptions(OpenAiChatOptions.builder().outputSchema(outputConverter.getJsonSchema()))
                .build();
        this.userPrompt = userPrompt;
    }

    @Override
    public SummarizeResult summarize(String title, @Nullable String releaseVersion, String content) {
        ChatResponse response;
        try {
            response = chatClient.prompt()
                    .user(p -> p.text(userPrompt)
                            .param("title", title)
                            .param("releaseVersion", releaseVersion == null ? "" : releaseVersion)
                            .param("content", content))
                    .call()
                    .chatResponse();
        } catch (OpenAIServiceException e) {
            String reason = e.code().orElse("HTTP " + e.statusCode());
            throw new SummarizeException("OpenAI 요약 요청 실패 (" + reason + ")", e);
        }

        Generation generation = response == null ? null : response.getResult();
        if (generation == null) {
            throw new SummarizeException("OpenAI 요약 응답이 없습니다.");
        }

        FinishReasonCategory finishReason = generation.getMetadata().getFinishReasonCategory();
        if (finishReason == FinishReasonCategory.TRUNCATED) {
            throw new SummarizeException("OpenAI 요약이 출력 토큰 한도에서 중단되었습니다.");
        }
        if (finishReason != FinishReasonCategory.COMPLETED) {
            throw new SummarizeException("OpenAI 요약이 정상적으로 완료되지 않았습니다 (" + finishReason + ")");
        }

        String text = generation.getOutput().getText();
        if (text == null || text.isBlank()) {
            throw new SummarizeException("OpenAI 요약 응답이 비어 있습니다.");
        }
        try {
            return outputConverter.convert(text);
        } catch (JacksonException e) {
            throw new SummarizeException("OpenAI 요약 응답을 JSON으로 읽을 수 없습니다.", e);
        }
    }

}
