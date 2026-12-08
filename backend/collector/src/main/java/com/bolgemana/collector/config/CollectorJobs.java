package com.bolgemana.collector.config;

import com.bolgemana.collector.application.SummaryOutcome;
import com.bolgemana.collector.application.ToolUpdateCollectService;
import com.bolgemana.collector.application.ToolUpdateFacade;
import com.bolgemana.collector.application.UpdateSummarizeService;
import com.bolgemana.time.KoreanTime;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
class CollectorJobs {

    private final ToolUpdateFacade facade;

    CollectorJobs(ToolUpdateFacade facade) {
        this.facade = facade;
    }

    @Scheduled(cron = "${bolgemana.collector.cron:-}", zone = KoreanTime.ZONE_NAME)
    void collectAndSummarize() {
        facade.run();
    }

    @Bean
    @ConditionalOnProperty(name = "bolgemana.collector.run-once", havingValue = "true")
    ApplicationRunner collectorRunOnce(UpdateSummarizeService summaries, Environment environment) {
        return args -> {
            Long rawUpdateId = environment.getProperty("bolgemana.collector.retry-raw-update-id", Long.class);
            if (rawUpdateId == null) {
                facade.run();
            } else {
                SummaryOutcome outcome = summaries.retry(rawUpdateId);
                if (outcome != SummaryOutcome.COMPLETED) {
                    throw new IllegalStateException("요약 재실행 실패 rawUpdateId=%d, outcome=%s".formatted(rawUpdateId, outcome));
                }
            }
        };
    }

    @Bean
    @ConditionalOnProperty(name = "bolgemana.collector.collect-only", havingValue = "true")
    ApplicationRunner collectOnly(ToolUpdateCollectService collector) {
        return args -> collector.collect();
    }
}
