package com.bolgemana.collector.application;

import com.bolgemana.collector.application.collector.UpdateCollector;
import com.bolgemana.collector.application.collector.dto.UpdateCollectResult;
import com.bolgemana.collector.util.HashUtils;
import com.bolgemana.domain.RawUpdate;
import com.bolgemana.domain.RawUpdateRepository;
import com.bolgemana.domain.Tool;
import com.bolgemana.domain.ToolRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service

public class ToolUpdateCollectService {

    private final List<UpdateCollector> updateCollectorList;
    private final ToolRepository toolRepository;
    private final RawUpdateRepository rawUpdateRepository;

    public ToolUpdateCollectService(List<UpdateCollector> updateCollectorList, ToolRepository toolRepository, RawUpdateRepository rawUpdateRepository) {
        this.updateCollectorList = updateCollectorList;
        this.toolRepository = toolRepository;
        this.rawUpdateRepository = rawUpdateRepository;
    }

    @Transactional
    public void collect() {
        List<Tool> toolList = toolRepository.findAllByActiveIsTrue();

        for (Tool tool : toolList) {
            UpdateCollector updateCollect = getUpdateCollect(tool);
            UpdateCollectResult collectResult = updateCollect.execute();
            if (!collectResult.isUpdateModified()) {
                continue;
            }

            List<RawUpdate> rawUpdateList = toRawUpdates(tool, collectResult);

            rawUpdateRepository.saveAll(rawUpdateList);
        }
    }

    private UpdateCollector getUpdateCollect(Tool tool) {
        return updateCollectorList.stream()
                .filter(collector -> collector.support(tool))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("미지원 툴입니다.")); // TODO Exception 구체화 필요
    }

    private static List<RawUpdate> toRawUpdates(Tool tool, UpdateCollectResult collectResult) {
        LocalDateTime collectedAt = LocalDateTime.now();
        return collectResult.collectedUpdateList().stream()
                .map(update -> RawUpdate.create(
                                tool.getId(),
                                update.externalId(),
                                HashUtils.sha256(update.title(), update.body()),
                                update.title(),
                                update.body(),
                                update.sourceUrl(),
                                update.publishedAt(),
                                collectedAt
                        )
                )
                .toList();
    }

}
