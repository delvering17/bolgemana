package com.bolgemana.mail.digest;

import com.bolgemana.mail.digest.DigestToolUpdates.DigestUpdate;

import java.util.List;

record DigestContent(List<DigestToolUpdates> toolUpdates) {

    DigestContent {
        toolUpdates = List.copyOf(toolUpdates);
    }

    boolean isEmpty() {
        return toolUpdates.isEmpty();
    }

    List<Long> summaryIds() {
        return toolUpdates.stream().flatMap(tool -> tool.updates().stream()).map(DigestUpdate::summaryId).toList();
    }
}
