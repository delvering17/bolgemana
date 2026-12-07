package com.bolgemana.collector.application;

import com.bolgemana.collector.application.collector.UpdateCollector;
import com.bolgemana.collector.application.collector.dto.UpdateCollectResult;
import com.bolgemana.domain.Tool;
import com.bolgemana.domain.ToolRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ToolUpdateCollectService {

    private static final Logger log = LoggerFactory.getLogger(ToolUpdateCollectService.class);

    private final List<UpdateCollector> updateCollectorList;
    private final ToolRepository toolRepository;
    private final ToolUpdateWriter writer;

    public ToolUpdateCollectService(List<UpdateCollector> updateCollectorList, ToolRepository toolRepository, ToolUpdateWriter writer) {
        this.updateCollectorList = updateCollectorList;
        this.toolRepository = toolRepository;
        this.writer = writer;
    }

    @Transactional(propagation = Propagation.NEVER)
    public void collect() {
        List<Tool> toolList = toolRepository.findAllByActiveIsTrueOrderByIdAsc();

        for (Tool tool : toolList) {
            try {
                updateCollectorList.stream()
                        .filter(collector -> collector.support(tool))
                        .findFirst()
                        .ifPresent(collector -> collectBy(tool, collector));
            } catch (RuntimeException e) {
                log.warn("[수집] 툴별 수집 실패 slug={}, reason={}", tool.getSlug(), e.getMessage());
            }
        }
    }

    private void collectBy(Tool tool, UpdateCollector collector) {
        UpdateCollectResult collected = collector.execute(tool);
        if (collected.sourceModified()) {
            writer.save(tool.getId(), tool.getEtag(), collected);
        }
    }
}
