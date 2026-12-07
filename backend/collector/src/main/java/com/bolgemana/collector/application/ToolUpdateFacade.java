package com.bolgemana.collector.application;

import org.springframework.stereotype.Service;

@Service
public class ToolUpdateFacade {

    private final ToolUpdateCollectService toolUpdateCollectService;
    private final UpdateSummarizeService updateSummarizeService;

    public ToolUpdateFacade(ToolUpdateCollectService toolUpdateCollectService, UpdateSummarizeService updateSummarizeService) {
        this.toolUpdateCollectService = toolUpdateCollectService;
        this.updateSummarizeService = updateSummarizeService;
    }

    public synchronized void run() {
        toolUpdateCollectService.collect();
        updateSummarizeService.summarize();
    }

}
