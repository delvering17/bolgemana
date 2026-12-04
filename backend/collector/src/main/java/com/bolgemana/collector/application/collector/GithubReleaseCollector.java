package com.bolgemana.collector.application.collector;

import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import com.bolgemana.collector.application.collector.dto.UpdateCollectResult;
import com.bolgemana.domain.SourceType;
import com.bolgemana.domain.Tool;
import org.springframework.stereotype.Component;

@Component
public class GithubReleaseCollector implements UpdateCollector {

    @Override
    public UpdateCollectResult execute() {
        return null;
    }

    @Override
    public boolean support(Tool tool) {
        return SourceType.GITHUB_RELEASES.equals(tool.getSourceType());
    }

}
