package com.bolgemana.collector.application;

import com.bolgemana.domain.ToolRepository;
import org.springframework.stereotype.Service;

@Service
public class ToolUpdateFacade {

    private final ToolUpdateCollectService toolUpdateCollectService;
    private final UpdateSummarizeService updateSummarizeService;

    public ToolUpdateFacade(ToolUpdateCollectService toolUpdateCollectService, UpdateSummarizeService updateSummarizeService) {
        this.toolUpdateCollectService = toolUpdateCollectService;
        this.updateSummarizeService = updateSummarizeService;
    }

    public void run() {
        toolUpdateCollectService.collect();
        updateSummarizeService.summarize();
    }

}
