package com.bolgemana.collector.application;

import com.bolgemana.collector.application.ToolUpdateCollectService.CollectionRun;
import org.springframework.stereotype.Service;

@Service
public class ToolUpdateFacade {

    private final ToolUpdateCollectService toolUpdateCollectService;
    private final UpdateSummarizeService updateSummarizeService;

    public ToolUpdateFacade(ToolUpdateCollectService toolUpdateCollectService, UpdateSummarizeService updateSummarizeService) {
        this.toolUpdateCollectService = toolUpdateCollectService;
        this.updateSummarizeService = updateSummarizeService;
    }

    public synchronized CollectionRun run() {
        CollectionRun collection = toolUpdateCollectService.collect();
        updateSummarizeService.summarize();
        return collection;
    }

}
