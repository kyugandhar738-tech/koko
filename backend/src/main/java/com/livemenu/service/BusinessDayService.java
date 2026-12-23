package com.livemenu.service;

import com.livemenu.domain.Restaurant;
import org.springframework.stereotype.Service;

import java.time.*;

@Service
public class BusinessDayService {

    private final Clock clock;

    public BusinessDayService() {
        this(Clock.systemUTC());
    }

    public BusinessDayService(Clock clock) {
        this.clock = clock;
    }

    /**
     * Computes business_date = (current time in restaurant timezone - day_reset_time).date
     */
    public LocalDate currentBusinessDate(Restaurant restaurant) {
        ZoneId zoneId = ZoneId.of(restaurant.getTimezone());
        ZonedDateTime nowInTz = ZonedDateTime.now(clock).withZoneSameInstant(zoneId);
        Duration resetOffset = Duration.between(LocalTime.MIN, restaurant.getDayResetTime());
        return nowInTz.minus(resetOffset).toLocalDate();
    }

    /**
     * Computes the exact Instant when the current business day resets to the next day.
     */
    public Instant nextResetAt(Restaurant restaurant) {
        ZoneId zoneId = ZoneId.of(restaurant.getTimezone());
        LocalDate businessDate = currentBusinessDate(restaurant);
        LocalDateTime nextResetLocal = businessDate.plusDays(1).atTime(restaurant.getDayResetTime());
        return nextResetLocal.atZone(zoneId).toInstant();
    }

    /**
     * Returns true when an item is hidden for the current business day.
     */
    public boolean isHiddenOnBusinessDate(LocalDate unavailableOn, LocalDate businessDate) {
        return unavailableOn != null && unavailableOn.equals(businessDate);
    }
}
