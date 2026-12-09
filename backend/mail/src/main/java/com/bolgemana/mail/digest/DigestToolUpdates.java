package com.bolgemana.mail.digest;

import com.bolgemana.domain.Tool;
import com.bolgemana.domain.UpdateSummary;

import java.util.List;

record DigestToolUpdates(String toolName, List<DigestUpdate> updates) {

    static DigestToolUpdates from(Tool tool, List<UpdateSummary> summaries) {
        List<DigestUpdate> updates = summaries.stream().map(DigestUpdate::from).toList();
        return new DigestToolUpdates(tool.getDisplayName(), updates);
    }

    record DigestUpdate(Long summaryId, String title, String content, String sourceUrl) {

        private static DigestUpdate from(UpdateSummary summary) {
            return new DigestUpdate(summary.getId(), summary.getTitle(), summary.getContent(), summary.getSourceUrl());
        }
    }
}
