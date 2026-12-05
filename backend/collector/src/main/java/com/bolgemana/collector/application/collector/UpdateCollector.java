package com.bolgemana.collector.application.collector;

import com.bolgemana.collector.application.collector.dto.UpdateCollectResult;
import com.bolgemana.domain.Tool;

public interface UpdateCollector {

    UpdateCollectResult execute(Tool tool);

    boolean support(Tool tool);

}
