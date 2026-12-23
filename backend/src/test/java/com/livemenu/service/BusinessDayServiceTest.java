package com.livemenu.service;

import com.livemenu.domain.Restaurant;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessDayServiceTest {

    private Restaurant restaurant(String timezone, LocalTime resetTime) {
        Restaurant r = new Restaurant(UUID.randomUUID(), UUID.randomUUID(), "spice-garden", "Spice Garden");
        r.setTimezone(timezone);
        r.setDayResetTime(resetTime);
        return r;
    }

    @Test
    void beforeDayReset_belongsToPreviousBusinessDate() {
        // 2026-12-23 03:30 IST = 2026-12-22 22:00 UTC
        Instant instant = ZonedDateTime.of(2026, 12, 23, 3, 30, 0, 0, ZoneId.of("Asia/Kolkata")).toInstant();
        BusinessDayService service = new BusinessDayService(Clock.fixed(instant, ZoneOffset.UTC));
        Restaurant r = restaurant("Asia/Kolkata", LocalTime.of(4, 0));

        assertThat(service.currentBusinessDate(r)).isEqualTo(LocalDate.of(2026, 12, 22));
        assertThat(service.nextResetAt(r))
                .isEqualTo(ZonedDateTime.of(2026, 12, 23, 4, 0, 0, 0, ZoneId.of("Asia/Kolkata")).toInstant());
    }

    @Test
    void atDayReset_advancesToNewBusinessDate() {
        Instant instant = ZonedDateTime.of(2026, 12, 23, 4, 0, 0, 0, ZoneId.of("Asia/Kolkata")).toInstant();
        BusinessDayService service = new BusinessDayService(Clock.fixed(instant, ZoneOffset.UTC));
        Restaurant r = restaurant("Asia/Kolkata", LocalTime.of(4, 0));

        assertThat(service.currentBusinessDate(r)).isEqualTo(LocalDate.of(2026, 12, 23));
        assertThat(service.nextResetAt(r))
                .isEqualTo(ZonedDateTime.of(2026, 12, 24, 4, 0, 0, 0, ZoneId.of("Asia/Kolkata")).toInstant());
    }

    @Test
    void midnightReset_switchesAtMidnight() {
        Instant beforeMidnight = ZonedDateTime.of(2026, 12, 23, 23, 59, 0, 0, ZoneId.of("Asia/Kolkata")).toInstant();
        BusinessDayService serviceBefore = new BusinessDayService(Clock.fixed(beforeMidnight, ZoneOffset.UTC));
        Restaurant r = restaurant("Asia/Kolkata", LocalTime.MIDNIGHT);

        assertThat(serviceBefore.currentBusinessDate(r)).isEqualTo(LocalDate.of(2026, 12, 23));

        Instant afterMidnight = ZonedDateTime.of(2026, 12, 24, 0, 1, 0, 0, ZoneId.of("Asia/Kolkata")).toInstant();
        BusinessDayService serviceAfter = new BusinessDayService(Clock.fixed(afterMidnight, ZoneOffset.UTC));
        assertThat(serviceAfter.currentBusinessDate(r)).isEqualTo(LocalDate.of(2026, 12, 24));
    }

    @Test
    void hiddenOnlyWhenUnavailableOnEqualsBusinessDate() {
        BusinessDayService service = new BusinessDayService();
        LocalDate today = LocalDate.of(2026, 12, 23);

        assertThat(service.isHiddenOnBusinessDate(null, today)).isFalse();
        assertThat(service.isHiddenOnBusinessDate(today.minusDays(1), today)).isFalse();
        assertThat(service.isHiddenOnBusinessDate(today, today)).isTrue();
    }
}
