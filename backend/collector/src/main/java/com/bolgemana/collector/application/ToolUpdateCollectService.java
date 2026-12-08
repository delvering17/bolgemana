package com.bolgemana.collector.application;

import com.bolgemana.collector.application.collector.UpdateCollector;
import com.bolgemana.collector.application.collector.dto.UpdateCollectResult;
import com.bolgemana.collector.support.error.NotSupportToolException;
import com.bolgemana.collector.support.error.base.ExternalApiException;
import com.bolgemana.domain.Tool;
import com.bolgemana.domain.ToolRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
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
    public CollectionRun collect() {
        List<Tool> toolList = toolRepository.findAllByActiveIsTrueOrderByIdAsc();
        int failed = 0;

        for (Tool tool : toolList) {
            if (!collectTool(tool)) {
                failed++;
            }
        }
        CollectionRun run = new CollectionRun(toolList.size(), failed);
        log.info("[수집] 실행 결과 {}", run);
        return run;
    }

    private boolean collectTool(Tool tool) {
        UpdateCollectResult collected;
        try {
            UpdateCollector collector = updateCollectorList.stream()
                    .filter(candidate -> candidate.support(tool))
                    .findFirst()
                    .orElseThrow(NotSupportToolException::new);
            collected = collector.execute(tool);
        } catch (ExternalApiException e) {
            logFailure(tool, e.getErrorCode(), e.getErrorHttpStatus(), e.getMessage(), e.getCause());
            return false;
        } catch (NotSupportToolException e) {
            logFailure(tool, e.getErrorCode(), null, e.getMessage(), null);
            return false;
        } catch (RuntimeException e) {
            logFailure(tool, "COLLECT_SOURCE_PROCESSING_FAILED", null, "수집 원본 처리 중 오류가 발생했습니다.", e);
            return false;
        }

        if (collected.sourceModified()) {
            try {
                writer.save(tool.getId(), tool.getEtag(), collected);
            } catch (RuntimeException e) {
                logFailure(tool, "COLLECT_SAVE_FAILED", null, "수집 결과를 저장하지 못했습니다.", e);
                return false;
            }
        }
        return true;
    }

    private void logFailure(Tool tool, String code, HttpStatusCode status, String reason, Throwable cause) {
        log.warn("[수집] 실패 slug={}, sourceType={}, code={}, httpStatus={}, reason={}, cause={}",
                tool.getSlug(), tool.getSourceType(), code, status == null ? null : status.value(), reason,
                cause == null ? null : cause.getClass().getSimpleName());
    }

    public record CollectionRun(int sourceCount, int failedCount) {
    }
}
