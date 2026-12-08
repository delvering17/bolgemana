package com.bolgemana.time;

import org.springframework.scheduling.support.CronExpression;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class DigestCalendar {

    private static final String DEFAULT_CRON = "0 10 9 * * *";
    public static final String CRON_PROPERTY = "${bolgemana.digest.cron:${DIGEST_CRON:" + DEFAULT_CRON + "}}";

    private final CronExpression schedule;

    public DigestCalendar(String cron) {
        schedule = CronExpression.parse("-".equals(cron) ? DEFAULT_CRON : cron);
    }

    public LocalDate issueDate(LocalDateTime summarizedAt) {
        LocalDate day = summarizedAt.toLocalDate();
        LocalDateTime firstSend = firstSendOnOrAfter(day);
        if (summarizedAt.isBefore(firstSend)) {
            return firstSend.toLocalDate();
        }
        // 구독자별 발송 이력은 하루에 한 건이므로 다음 날짜의 발송을 찾는다.
        return firstSendOnOrAfter(day.plusDays(1)).toLocalDate();
    }

    private LocalDateTime firstSendOnOrAfter(LocalDate day) {
        LocalDateTime firstSend = schedule.next(day.atStartOfDay().minusNanos(1));
        if (firstSend == null) {
            throw new IllegalStateException("뉴스레터 발송 예정일을 계산할 수 없습니다. cron=" + schedule);
        }
        return firstSend;
    }
}
