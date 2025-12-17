package com.example.calenderservice.Dto;

import lombok.Builder;
import java.time.ZonedDateTime;
import java.util.List;

@Builder(toBuilder = true)
public record AvailabilityDto(
        String username,
        String timezone,
        List<TimeSlot> busySlots,
        List<TimeSlot> availableSlots
) {
    @Builder(toBuilder = true)
    public record TimeSlot(
            ZonedDateTime start,
            ZonedDateTime end,
            String eventTitle // Optional: for busy slots
    ) {}
} 