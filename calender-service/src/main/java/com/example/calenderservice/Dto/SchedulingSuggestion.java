package com.example.calenderservice.Dto;

import lombok.Builder;
import java.time.ZonedDateTime;
import java.util.List;

@Builder(toBuilder = true)
public record SchedulingSuggestion(
        ZonedDateTime suggestedStart,
        ZonedDateTime suggestedEnd,
        List<UserAvailability> participants,
        String description
) {
    @Builder(toBuilder = true)
    public record UserAvailability(
            String username,
            String timezone,
            String localTime, // Formatted local time for this user
            boolean isAvailable
    ) {}
} 