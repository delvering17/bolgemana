package com.bolgemana.collector.application.summarizer;

import com.bolgemana.collector.support.error.SummaryInputTooLongException;
import com.knuddels.jtokkit.Encodings;
import com.knuddels.jtokkit.api.Encoding;
import com.knuddels.jtokkit.api.EncodingType;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.core.io.Resource;

import java.util.Map;

final class ReleaseNotePrompt {

    private final PromptTemplate userPrompt;
    private final Encoding tokenizer = Encodings.newLazyEncodingRegistry().getEncoding(EncodingType.O200K_BASE);
    private final int fixedInputTokens;
    private final int maxInputTokens;

    ReleaseNotePrompt(Resource userPrompt, String systemText, String outputSchema, int maxInputTokens) {
        if (maxInputTokens <= 0) {
            throw new IllegalArgumentException("bolgemana.collector.max-input-tokens는 양수여야 합니다.");
        }
        this.userPrompt = new PromptTemplate(userPrompt);
        this.fixedInputTokens = tokenizer.countTokensOrdinary(systemText) + tokenizer.countTokensOrdinary(outputSchema);
        this.maxInputTokens = maxInputTokens;
    }

    String render(String title, @Nullable String releaseVersion, String content) {
        String userText = userPrompt.render(Map.of("title", title,
                "releaseVersion", releaseVersion == null ? "" : releaseVersion, "content", content));
        int inputTokens = fixedInputTokens + tokenizer.countTokensOrdinary(userText);
        if (inputTokens > maxInputTokens) {
            throw new SummaryInputTooLongException("요약 입력 토큰 추정치가 한도를 초과했습니다 (%d > %d)."
                    .formatted(inputTokens, maxInputTokens));
        }
        return userText;
    }
}
