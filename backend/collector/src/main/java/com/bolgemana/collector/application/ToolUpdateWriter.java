package com.bolgemana.collector.application;

import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import com.bolgemana.collector.application.collector.dto.UpdateCollectResult;
import com.bolgemana.domain.RawUpdate;
import com.bolgemana.domain.RawUpdateRepository;
import com.bolgemana.domain.Tool;
import com.bolgemana.domain.ToolRepository;
import com.bolgemana.time.KoreanTime;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Component
class ToolUpdateWriter {

    private final ToolRepository tools;
    private final RawUpdateRepository updates;

    ToolUpdateWriter(ToolRepository tools, RawUpdateRepository updates) {
        this.tools = tools;
        this.updates = updates;
    }

    @Transactional
    public void save(Long toolId, String expectedEtag, UpdateCollectResult collected) {
        Tool tool = tools.findByIdForUpdate(toolId)
                .filter(current -> current.isActive() && Objects.equals(current.getEtag(), expectedEtag))
                .orElse(null);
        if (tool == null) {
            return;
        }

        if (!collected.updates().isEmpty()) {
            saveNewUpdates(toolId, collected.updates());
        }
        tool.updateEtag(collected.newEtag());
    }

    private void saveNewUpdates(Long toolId, List<CollectedUpdate> collectedUpdates) {
        List<String> externalIds = collectedUpdates.stream().map(CollectedUpdate::externalId).distinct().toList();
        Set<String> knownExternalIds = new HashSet<>(updates.findAllExistingIds(toolId, externalIds));
        LocalDateTime collectedAt = KoreanTime.now();
        List<RawUpdate> newUpdates = new ArrayList<>();
        for (CollectedUpdate update : collectedUpdates) {
            if (knownExternalIds.add(update.externalId())) {
                newUpdates.add(update.toRawUpdate(toolId, collectedAt));
            }
        }
        updates.saveAll(newUpdates);
    }
}
