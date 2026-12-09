package com.bolgemana.mail.job;

import com.bolgemana.mail.digest.DailyDigestService;
import com.bolgemana.time.DigestCalendar;
import com.bolgemana.time.KoreanTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "bolgemana.digest.run-once", havingValue = "false", matchIfMissing = true)
@EnableScheduling
class DigestSchedule {

    private static final Logger log = LoggerFactory.getLogger(DigestSchedule.class);

    private final DailyDigestService digest;

    DigestSchedule(DailyDigestService digest) {
        this.digest = digest;
    }

    @Scheduled(cron = DigestCalendar.CRON_PROPERTY, zone = KoreanTime.ZONE_NAME)
    void sendDailyDigest() {
        log.info("[다이제스트] 발송 결과 {}", digest.sendFor(KoreanTime.today()));
    }
}
