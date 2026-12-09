package com.bolgemana.collector.application.summarizer;

import com.bolgemana.collector.application.summarizer.dto.SummarizeResult;
import com.bolgemana.collector.support.error.SummarizeException;
import com.bolgemana.collector.support.error.SummarizeException.Reason;
import com.bolgemana.collector.support.error.SummaryInputTooLongException;
import com.knuddels.jtokkit.Encodings;
import com.knuddels.jtokkit.api.Encoding;
import com.knuddels.jtokkit.api.EncodingType;
import com.openai.errors.OpenAIServiceException;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;

import java.util.Map;

@Component
public class ReleaseNoteSummarizer implements UpdateSummarizer {

    private final ChatClient chatClient;
    private final PromptTemplate userPrompt;
    private final Encoding tokenizer = Encodings.newLazyEncodingRegistry().getEncoding(EncodingType.O200K_BASE);
    private final int maxInputTokens;
    private final int systemTokens;
    private final BeanOutputConverter<SummarizeResult> outputConverter =
            new BeanOutputConverter<>(SummarizeResult.class);

    public ReleaseNoteSummarizer(
            ChatClient.Builder chatClientBuilder,
            @Value("classpath:/prompts/release-note-summary-prompt.st") Resource systemPrompt,
            @Value("classpath:/prompts/release-note-summary-user-prompt.st") Resource userPrompt,
            @Value("${bolgemana.collector.max-input-tokens:111616}") int maxInputTokens
    ) {
        if (maxInputTokens <= 0) {
            throw new IllegalArgumentException("bolgemana.collector.max-input-tokens는 양수여야 합니다.");
        }
        String systemText = new PromptTemplate(systemPrompt).render();
        String outputSchema = outputConverter.getJsonSchema();
        this.chatClient = chatClientBuilder
                .defaultSystem(systemText)
                .defaultOptions(OpenAiChatOptions.builder().outputSchema(outputSchema))
                .build();
        this.userPrompt = new PromptTemplate(userPrompt);
        this.maxInputTokens = maxInputTokens;
        this.systemTokens = tokenizer.countTokensOrdinary(systemText) + tokenizer.countTokensOrdinary(outputSchema);
    }

    @Override
    public SummarizeResult summarize(String title, @Nullable String releaseVersion, String content) {
        String userText = userPrompt.render(Map.of("title", title,
                "releaseVersion", releaseVersion == null ? "" : releaseVersion, "content", content));
        int inputTokens = systemTokens + tokenizer.countTokensOrdinary(userText);
        if (inputTokens > maxInputTokens) {
            throw new SummaryInputTooLongException("요약 입력 토큰 추정치가 한도를 초과했습니다 (%d > %d)."
                    .formatted(inputTokens, maxInputTokens));
        }

        ChatResponse response = requestCompletion(userText);
        return parseCompletion(response);
    }

    private ChatResponse requestCompletion(String userText) {
        try {
            return chatClient.prompt()
                    .messages(new UserMessage(userText))
                    .call()
                    .chatResponse();
        } catch (OpenAIServiceException e) {
            String code = e.code().orElse("unknown");
            String details = "(HTTP %s, code=%s)".formatted(e.statusCode(), code);
            if ("context_length_exceeded".equals(code)) {
                throw new SummaryInputTooLongException("OpenAI 컨텍스트 한도를 초과했습니다. " + details, e);
            }
            throw new SummarizeException(Reason.SUMMARY_REQUEST_FAILED, "OpenAI 요약 요청 실패 " + details, e);
        }
    }

    private SummarizeResult parseCompletion(ChatResponse response) {
        Generation generation = response == null ? null : response.getResult();
        if (generation == null) {
            throw new SummarizeException(Reason.SUMMARY_RESPONSE_INVALID, "OpenAI 요약 응답이 없습니다.");
        }

        FinishReasonCategory finishReason = generation.getMetadata().getFinishReasonCategory();
        if (finishReason == FinishReasonCategory.TRUNCATED) {
            throw new SummarizeException(Reason.SUMMARY_OUTPUT_TRUNCATED, "OpenAI 요약이 출력 토큰 한도에서 중단되었습니다.");
        }
        if (finishReason != FinishReasonCategory.COMPLETED) {
            throw new SummarizeException(Reason.SUMMARY_RESPONSE_INVALID,
                    "OpenAI 요약이 정상적으로 완료되지 않았습니다 (" + finishReason + ")");
        }

        String text = generation.getOutput().getText();
        if (text == null || text.isBlank()) {
            throw new SummarizeException(Reason.SUMMARY_RESPONSE_INVALID, "OpenAI 요약 응답이 비어 있습니다.");
        }
        try {
            return outputConverter.convert(text);
        } catch (JacksonException e) {
            throw new SummarizeException(Reason.SUMMARY_RESPONSE_INVALID, "OpenAI 요약 응답을 JSON으로 읽을 수 없습니다.", e);
        }
    }

}
