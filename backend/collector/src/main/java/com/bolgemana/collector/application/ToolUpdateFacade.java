package com.bolgemana.collector.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ToolUpdateFacade {

    private final ToolUpdateCollectService toolUpdateCollectService;
    private final UpdateSummarizeService updateSummarizeService;

    public ToolUpdateFacade(ToolUpdateCollectService toolUpdateCollectService, UpdateSummarizeService updateSummarizeService) {
        this.toolUpdateCollectService = toolUpdateCollectService;
        this.updateSummarizeService = updateSummarizeService;
    }

    @Transactional(propagation = Propagation.NEVER)
    public synchronized void run() {
        toolUpdateCollectService.collect();
        updateSummarizeService.summarize();
    }

}
