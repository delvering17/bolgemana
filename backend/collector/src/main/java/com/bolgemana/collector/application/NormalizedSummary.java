package com.bolgemana.collector.application;

import com.bolgemana.collector.application.summarizer.dto.SummarizeResult;
import com.bolgemana.collector.support.error.SummarizeException;
import com.bolgemana.collector.support.error.SummarizeException.Reason;
import com.bolgemana.domain.UpdateSummary;

import java.nio.charset.StandardCharsets;

record NormalizedSummary(String title, String content) {

    NormalizedSummary {
        content = normalizeContent(content);
        validateTitle(title, !content.isEmpty());
        if (content.getBytes(StandardCharsets.UTF_8).length > UpdateSummary.CONTENT_MAX_BYTES) {
            throw new SummarizeException(Reason.SUMMARY_RESPONSE_INVALID, "요약 본문이 저장 가능한 바이트 수를 초과했습니다.");
        }
    }

    static NormalizedSummary from(SummarizeResult result, String originalTitle) {
        String content = normalizeContent(result == null ? null : result.content());
        String title = content.isEmpty() ? originalTitle : result.title();
        return new NormalizedSummary(title, content);
    }

    private static String normalizeContent(String content) {
        if (content == null) {
            throw new SummarizeException(Reason.SUMMARY_RESPONSE_INVALID, "요약 응답에 본문 필드가 없습니다.");
        }
        return content.isBlank() ? "" : content;
    }

    private static void validateTitle(String title, boolean hasContent) {
        if (title == null || title.isBlank()) {
            throw new SummarizeException(Reason.SUMMARY_RESPONSE_INVALID, "요약 응답에 제목이 없습니다.");
        }
        if (hasContent && (title.contains("\n") || title.contains("\r"))) {
            throw new SummarizeException(Reason.SUMMARY_RESPONSE_INVALID, "요약 제목은 한 줄이어야 합니다.");
        }
        if (title.codePointCount(0, title.length()) > UpdateSummary.TITLE_MAX_LENGTH) {
            throw new SummarizeException(Reason.SUMMARY_RESPONSE_INVALID, "요약 제목이 저장 가능한 글자 수를 초과했습니다.");
        }
    }
}
