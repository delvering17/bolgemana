package com.bolgemana.collector.application.collector.dto;

import java.util.List;

public record UpdateCollectResult(
        boolean sourceModified,
        String newEtag,
        List<CollectedUpdate> updates
) {
    public static UpdateCollectResult notModified() {
        return new UpdateCollectResult(false, null, List.of());
    }

    public static UpdateCollectResult modified(String newEtag, List<CollectedUpdate> updates) {
        return new UpdateCollectResult(true, newEtag, updates);
    }

}
