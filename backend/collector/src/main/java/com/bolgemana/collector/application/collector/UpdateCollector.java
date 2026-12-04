package com.bolgemana.collector.application.collector;

import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import com.bolgemana.collector.application.collector.dto.UpdateCollectResult;
import com.bolgemana.domain.Tool;

public interface UpdateCollector {

    UpdateCollectResult execute();

    boolean support(Tool tool);

}
