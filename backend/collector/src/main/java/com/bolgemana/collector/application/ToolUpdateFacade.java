package com.bolgemana.collector.application;

import com.bolgemana.collector.application.ToolUpdateCollectService.CollectionRun;
import com.bolgemana.collector.application.UpdateSummarizeService.SummaryRun;
import org.springframework.stereotype.Service;

@Service
public class ToolUpdateFacade {

    private final ToolUpdateCollectService toolUpdateCollectService;
    private final UpdateSummarizeService updateSummarizeService;

    public ToolUpdateFacade(ToolUpdateCollectService toolUpdateCollectService, UpdateSummarizeService updateSummarizeService) {
        this.toolUpdateCollectService = toolUpdateCollectService;
        this.updateSummarizeService = updateSummarizeService;
    }

    public synchronized UpdateRun run() {
        CollectionRun collection = toolUpdateCollectService.collect();
        SummaryRun summaries = updateSummarizeService.summarize();
        return new UpdateRun(collection, summaries);
    }

    public record UpdateRun(CollectionRun collection, SummaryRun summaries) {
    }
}
