package com.bolgemana.collector.application.collector.dto;

import java.util.List;

public record UpdateCollectResult(
        boolean isUpdateModified,
        String newEtag,
        List<CollectedUpdate> collectedUpdateList
) {
    public static UpdateCollectResult notModified() {
        return new UpdateCollectResult(false, null, List.of());
    }

    public static UpdateCollectResult of(String newEtag, List<CollectedUpdate> collectedUpdateList) {
        return new UpdateCollectResult(true, newEtag, collectedUpdateList);
    }

}
