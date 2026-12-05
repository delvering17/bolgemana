package com.bolgemana.collector.support.fixture;

import com.bolgemana.domain.SourceType;
import com.bolgemana.domain.Tool;

import java.time.LocalDateTime;

public final class ToolFixture {

    public static Tool of(String slug, String displayName) {
        return Tool.create(
                slug,
                displayName,
                SourceType.GITHUB_RELEASES,
                "https://api.github.com/repos/openai/codex/releases",
                LocalDateTime.now()
        );
    }

    public static Tool inactiveTool(String slug, String displayName) {
        Tool tool = Tool.create(
                slug,
                displayName,
                SourceType.GITHUB_RELEASES,
                "https://api.github.com/repos/openai/codex/releases",
                LocalDateTime.now()
        );
        tool.setInactive();
        return tool;
    }


}
