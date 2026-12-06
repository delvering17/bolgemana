package com.bolgemana.collector.application;

import com.bolgemana.collector.application.collector.UpdateCollector;
import com.bolgemana.collector.application.collector.dto.UpdateCollectResult;
import com.bolgemana.domain.RawUpdate;
import com.bolgemana.domain.RawUpdateRepository;
import com.bolgemana.domain.Tool;
import com.bolgemana.domain.ToolRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service

public class ToolUpdateCollectService {

    private final List<UpdateCollector> updateCollectorList;
    private final ToolRepository toolRepository;
    private final RawUpdateRepository rawUpdateRepository;

    private final Logger log = LoggerFactory.getLogger(this.getClass());

    public ToolUpdateCollectService(List<UpdateCollector> updateCollectorList, ToolRepository toolRepository, RawUpdateRepository rawUpdateRepository) {
        this.updateCollectorList = updateCollectorList;
        this.toolRepository = toolRepository;
        this.rawUpdateRepository = rawUpdateRepository;
    }

    @Transactional
    public void collect() {
        List<Tool> toolList = toolRepository.findAllByActiveIsTrue();

        for (Tool tool : toolList) {
            updateCollectorList.stream()
                    .filter(collector -> collector.support(tool))
                    .findFirst()
                    .ifPresent(collector -> collectBy(tool, collector));
        }
    }

    private void collectBy(Tool tool, UpdateCollector collector) {
        UpdateCollectResult collectResult = collector.execute(tool);

        if (!collectResult.isUpdateModified()) {
            log.info("[수집] {} 수정 되지 않아 pass", tool.getDisplayName());
            return;
        }
        List<RawUpdate> rawUpdateList = collectResult.toRawUpdates(tool.getId());
        List<RawUpdate> newUpdateList = extractNewUpdateList(tool, rawUpdateList);
        rawUpdateRepository.saveAll(newUpdateList);

        tool.updateEtag(collectResult.newEtag());
        toolRepository.save(tool);
    }

    private List<RawUpdate> extractNewUpdateList(Tool tool, List<RawUpdate> rawUpdateList) {
        if (rawUpdateList.isEmpty()) {
            return List.of();
        }

        List<String> collectedExternalIds = rawUpdateList.stream().map(RawUpdate::getExternalId).toList();
        Set<String> existingIds = rawUpdateRepository.findAllExistingIds(tool.getId(), collectedExternalIds);
        return rawUpdateList.stream()
                .filter(it -> !existingIds.contains(it.getExternalId()))
                .toList();
    }

}
