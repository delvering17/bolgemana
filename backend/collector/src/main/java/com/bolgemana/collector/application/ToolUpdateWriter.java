package com.bolgemana.collector.application;

import com.bolgemana.collector.application.collector.dto.UpdateCollectResult;
import com.bolgemana.domain.RawUpdate;
import com.bolgemana.domain.RawUpdateRepository;
import com.bolgemana.domain.ToolRepository;
import com.bolgemana.time.KoreanTime;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.HashSet;
import java.util.Objects;

@Component
class ToolUpdateWriter {

    private final ToolRepository tools;
    private final RawUpdateRepository updates;
    private final Clock clock;

    ToolUpdateWriter(ToolRepository tools, RawUpdateRepository updates, Clock clock) {
        this.tools = tools;
        this.updates = updates;
        this.clock = clock;
    }

    @Transactional
    public void save(Long toolId, String expectedEtag, UpdateCollectResult result) {
        var tool = tools.findByIdForUpdate(toolId)
                .filter(current -> current.isActive() && Objects.equals(current.getEtag(), expectedEtag))
                .orElse(null);
        if (tool == null) {
            return;
        }

        var collectedAt = KoreanTime.now(clock);
        var found = result.collectedUpdateList().stream()
                .map(update -> update.toRawUpdate(toolId, collectedAt)).toList();
        if (!found.isEmpty()) {
            var ids = found.stream().map(RawUpdate::getExternalId).toList();
            var known = new HashSet<>(updates.findAllExistingIds(toolId, ids));
            updates.saveAll(found.stream().filter(update -> known.add(update.getExternalId())).toList());
        }
        tool.updateEtag(result.newEtag());
    }
}
