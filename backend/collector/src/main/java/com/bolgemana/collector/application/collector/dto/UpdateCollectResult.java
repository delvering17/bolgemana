package com.bolgemana.collector.application.collector.dto;

import java.util.List;

public record UpdateCollectResult(
        boolean sourceModified,
        String newEtag,
        List<CollectedUpdate> updates,
        List<ChangelogSection> changelogSections
) {
    public UpdateCollectResult {
        updates = List.copyOf(updates);
        changelogSections = List.copyOf(changelogSections);
    }

    public static UpdateCollectResult notModified() {
        return new UpdateCollectResult(false, null, List.of(), List.of());
    }

    public static UpdateCollectResult modified(String newEtag, List<CollectedUpdate> updates) {
        return new UpdateCollectResult(true, newEtag, updates, List.of());
    }

    public static UpdateCollectResult datedChangelog(String newEtag, List<ChangelogSection> sections) {
        return new UpdateCollectResult(true, newEtag, List.of(), sections);
    }
}
