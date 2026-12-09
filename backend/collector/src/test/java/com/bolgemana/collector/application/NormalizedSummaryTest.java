package com.bolgemana.collector.application;

import com.bolgemana.collector.application.summarizer.dto.SummarizeResult;
import com.bolgemana.collector.support.error.SummarizeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NormalizedSummaryTest {

    @Test
    @DisplayName("공백 본문은 직접 생성해도 빈 문자열이 되고 모델 응답은 원제를 사용한다")
    void normalizesWhitespaceBeforeValidatingTitle() {
        String originalTitle = "원본\n제목";
        String whitespace = " \n\t";
        NormalizedSummary summary = new NormalizedSummary(originalTitle, whitespace);

        assertThat(summary.content()).isEmpty();
        assertThat(NormalizedSummary.from(new SummarizeResult(null, whitespace), originalTitle))
                .isEqualTo(summary);
    }

    @Test
    @DisplayName("본문과 제목이 모두 없으면 직접 생성할 때도 본문 오류를 먼저 보고한다")
    void rejectsMissingBodyBeforeTitle() {
        assertThatThrownBy(() -> new NormalizedSummary(null, null))
                .isInstanceOfSatisfying(SummarizeException.class, failure ->
                        assertThat(failure.getErrorCode()).isEqualTo("SUMMARY_RESPONSE_INVALID"))
                .hasMessage("요약 응답에 본문 필드가 없습니다.");
    }
}
