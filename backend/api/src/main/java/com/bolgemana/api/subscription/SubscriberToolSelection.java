package com.bolgemana.api.subscription;

import com.bolgemana.domain.SubscriberTool;
import com.bolgemana.domain.SubscriberToolRepository;
import com.bolgemana.domain.Tool;
import com.bolgemana.domain.ToolRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
class SubscriberToolSelection {

    private final SubscriberToolRepository selections;
    private final ToolRepository tools;

    SubscriberToolSelection(SubscriberToolRepository selections, ToolRepository tools) {
        this.selections = selections;
        this.tools = tools;
    }

    List<Long> findToolIds(Long subscriberId) {
        return selections.findAllByIdSubscriberIdOrderByIdToolId(subscriberId).stream()
                .map(SubscriberTool::getToolId)
                .toList();
    }

    Set<Long> validate(List<Long> requested) {
        Set<Long> toolIds = Set.copyOf(requested);
        List<Tool> found = tools.findAllById(toolIds);
        if (toolIds.isEmpty() || found.size() != toolIds.size() || found.stream().anyMatch(tool -> !tool.isActive())) {
            throw new SubscriptionException(SubscriptionError.INVALID_TOOL_SELECTION);
        }
        return toolIds;
    }

    void replace(Long subscriberId, Set<Long> toolIds) {
        selections.deleteSelection(subscriberId);
        List<SubscriberTool> selection = toolIds.stream().sorted().map(id -> new SubscriberTool(subscriberId, id)).toList();
        selections.saveAll(selection);
    }
}
