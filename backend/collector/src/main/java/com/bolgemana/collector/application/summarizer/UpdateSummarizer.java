package com.bolgemana.collector.application.summarizer;

import com.bolgemana.collector.application.summarizer.dto.SummarizeResult;
import org.jspecify.annotations.Nullable;

public interface UpdateSummarizer {

    SummarizeResult summarize(String title, @Nullable String releaseVersion, String content);

}
