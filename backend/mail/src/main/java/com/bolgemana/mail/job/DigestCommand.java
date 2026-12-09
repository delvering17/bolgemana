package com.bolgemana.mail.job;

import com.bolgemana.mail.digest.DailyDigestService;
import com.bolgemana.mail.digest.DigestDeliveries;
import com.bolgemana.mail.digest.DigestSendSummary;
import com.bolgemana.time.KoreanTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.time.LocalDate;

@Configuration(proxyBeanMethods = false)
class DigestCommand {

    private static final Logger log = LoggerFactory.getLogger(DigestCommand.class);

    @Bean
    @ConditionalOnProperty(name = "bolgemana.digest.run-once", havingValue = "true")
    ApplicationRunner digestRunOnce(DailyDigestService digest, DigestDeliveries deliveries, Environment environment) {
        return args -> {
            Long deliveryId = environment.getProperty("bolgemana.digest.reconcile-delivery-id", Long.class);
            if (deliveryId != null) {
                boolean delivered = environment.getRequiredProperty("bolgemana.digest.delivered", Boolean.class);
                deliveries.reconcile(deliveryId, delivered);
                log.info("[다이제스트] 확인된 SMTP 결과 반영 deliveryId={}, delivered={}", deliveryId, delivered);
                return;
            }
            sendForRequestedDate(digest, environment.getProperty("bolgemana.digest.date"));
        };
    }

    private void sendForRequestedDate(DailyDigestService digest, String dateOption) {
        LocalDate date = dateOption == null ? KoreanTime.today() : LocalDate.parse(dateOption);
        DigestSendSummary sendSummary = digest.sendFor(date);
        log.info("[다이제스트] 발송 결과 {}", sendSummary);
        if (sendSummary.requiresAttention()) {
            throw new IllegalStateException("다이제스트 발송 처리 확인 필요 failedCount=%d, unconfirmedDeliveryIds=%s"
                    .formatted(sendSummary.failedCount(), sendSummary.unconfirmedDeliveryIds()));
        }
    }
}
