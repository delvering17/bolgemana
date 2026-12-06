package com.bolgemana.api.subscription;

import com.bolgemana.domain.ToolRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
class ToolController {

    private final ToolRepository tools;

    ToolController(ToolRepository tools) {
        this.tools = tools;
    }

    @GetMapping("/api/tools")
    List<ToolResponse> findActiveTools() {
        return tools.findAllByActiveIsTrueOrderByIdAsc().stream()
                .map(tool -> new ToolResponse(tool.getId(), tool.getSlug(), tool.getDisplayName()))
                .toList();
    }

    record ToolResponse(Long id, String slug, String displayName) {
    }
}
