package com.bolgemana.collector.application.collector.dto;

import com.bolgemana.domain.RawUpdate;

import java.time.LocalDateTime;
import java.time.ZoneId;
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

    public List<RawUpdate> toRawUpdates(Long toolId) {
        LocalDateTime collectedAt = LocalDateTime.now(ZoneId.of("Asia/Seoul"));
        return collectedUpdateList.stream()
                .map(update -> update.toRawUpdate(toolId, collectedAt))
                .toList();
    }

}
