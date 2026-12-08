package com.bolgemana.mail.digest;

import com.bolgemana.domain.SubscriberRepository;
import com.bolgemana.domain.Tool;
import com.bolgemana.domain.ToolRepository;
import com.bolgemana.domain.UpdateSummary;
import com.bolgemana.domain.UpdateSummaryRepository;
import com.bolgemana.mail.digest.DigestToolUpdates.DigestUpdate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
class DigestContentReader {

    private final SubscriberRepository subscribers;
    private final UpdateSummaryRepository summaries;
    private final ToolRepository tools;

    DigestContentReader(SubscriberRepository subscribers, UpdateSummaryRepository summaries, ToolRepository tools) {
        this.subscribers = subscribers;
        this.summaries = summaries;
        this.tools = tools;
    }

    @Transactional
    public List<Long> findRecipientIds(LocalDate date) {
        // 발송일 배정을 마친 요약이 커밋된 뒤 대상 조회를 시작한다.
        summaries.lockIssueAssignment();
        return subscribers.findDigestRecipientIds(date);
    }

    DigestContent read(Long subscriberId, LocalDate date) {
        Map<Long, List<UpdateSummary>> updatesByTool = summaries.findDigestEntries(subscriberId, date).stream()
                .filter(summary -> !summary.getContent().isBlank())
                .collect(Collectors.groupingBy(UpdateSummary::getToolId, LinkedHashMap::new, Collectors.toList()));
        if (updatesByTool.isEmpty()) {
            return new DigestContent(List.of());
        }

        Map<Long, Tool> toolsById = tools.findAllById(updatesByTool.keySet()).stream()
                .collect(Collectors.toMap(Tool::getId, Function.identity()));
        List<DigestToolUpdates> toolUpdates = new ArrayList<>();
        for (Map.Entry<Long, List<UpdateSummary>> entry : updatesByTool.entrySet()) {
            Tool tool = toolsById.get(entry.getKey());
            if (tool == null) {
                continue;
            }
            List<DigestUpdate> updates = entry.getValue().stream()
                    .map(summary -> new DigestUpdate(summary.getId(), summary.getTitle(), summary.getContent(), summary.getSourceUrl()))
                    .toList();
            toolUpdates.add(new DigestToolUpdates(tool.getDisplayName(), updates));
        }
        return new DigestContent(toolUpdates);
    }
}
