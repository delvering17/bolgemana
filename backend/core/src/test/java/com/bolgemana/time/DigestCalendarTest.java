package com.bolgemana.time;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class DigestCalendarTest {

    @Test
    @DisplayName("예약이 꺼져 있어도 기본 발송 시각부터 다음 날 발송분으로 배정한다")
    void usesDefaultCutoffForManualSending() {
        DigestCalendar calendar = new DigestCalendar("-");
        LocalDate yearEnd = LocalDate.of(2026, 12, 31);
        LocalDateTime cutoff = yearEnd.atTime(9, 10);

        assertThat(calendar.issueDate(cutoff.minusSeconds(1))).isEqualTo(yearEnd);
        assertThat(calendar.issueDate(cutoff)).isEqualTo(yearEnd.plusDays(1));
        assertThat(calendar.issueDate(cutoff.plusSeconds(1))).isEqualTo(yearEnd.plusDays(1));
        assertThat(calendar.issueDate(yearEnd.plusDays(1).atStartOfDay())).isEqualTo(yearEnd.plusDays(1));
    }

    @Test
    @DisplayName("발송 시각 변경과 일정에 없는 날짜를 반영한다")
    void usesConfiguredSendDays() {
        DigestCalendar calendar = new DigestCalendar("0 30 8 * * MON-FRI");
        LocalDate friday = LocalDate.of(2026, 12, 4);
        LocalDate monday = friday.plusDays(3);

        assertThat(calendar.issueDate(friday.atTime(8, 29, 59))).isEqualTo(friday);
        assertThat(calendar.issueDate(friday.atTime(8, 30))).isEqualTo(monday);
        assertThat(calendar.issueDate(friday.plusDays(1).atStartOfDay())).isEqualTo(monday);
    }

    @Test
    @DisplayName("하루에 발송 스케줄이 여러 개 있으면 첫 시각으로 발송분을 나눈다")
    void usesFirstSendOfTheDay() {
        DigestCalendar calendar = new DigestCalendar("0 10 9,18 * * *");
        LocalDate day = LocalDate.of(2026, 12, 4);

        assertThat(calendar.issueDate(day.atTime(9, 9))).isEqualTo(day);
        assertThat(calendar.issueDate(day.atTime(9, 10))).isEqualTo(day.plusDays(1));
    }
}
