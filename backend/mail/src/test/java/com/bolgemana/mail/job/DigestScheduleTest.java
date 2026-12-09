package com.bolgemana.mail.job;

import com.bolgemana.mail.digest.DailyDigestService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.support.SimpleTriggerContext;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class DigestScheduleTest {

    @Mock
    private DailyDigestService digest;

    @Mock
    private TaskScheduler scheduler;

    @Test
    @DisplayName("기본 뉴스레터 예약 시각은 한국 시각 09:10이다")
    void schedulesDigestAtNineTenInKorea() {
        context().run(application -> {
            ArgumentCaptor<Trigger> trigger = ArgumentCaptor.forClass(Trigger.class);
            verify(scheduler).schedule(any(Runnable.class), trigger.capture());
            Clock afterSendTime = Clock.fixed(Instant.parse("2026-12-02T01:00:00Z"), ZoneOffset.UTC);
            assertThat(trigger.getValue().nextExecution(new SimpleTriggerContext(afterSendTime)))
                    .isEqualTo(Instant.parse("2026-12-03T00:10:00Z"));
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"DIGEST_CRON=-", "bolgemana.digest.run-once=true"})
    @DisplayName("예약을 끄거나 수동 실행 모드로 시작하면 자동 발송을 예약하지 않는다")
    void disablesScheduledDigest(String property) {
        context().withPropertyValues(property).run(application -> {
            assertThat(application).hasNotFailed();
            verifyNoInteractions(scheduler, digest);
        });
    }

    private ApplicationContextRunner context() {
        return new ApplicationContextRunner()
                .withInitializer(context -> context.getEnvironment().getPropertySources()
                        .remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME))
                .withUserConfiguration(DigestSchedule.class)
                .withBean(DailyDigestService.class, () -> digest)
                .withBean(TaskScheduler.class, () -> scheduler);
    }
}
