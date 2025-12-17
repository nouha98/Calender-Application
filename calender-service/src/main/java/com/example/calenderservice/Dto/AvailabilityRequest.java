package com.example.calenderservice.Dto;

import lombok.Builder;
import java.time.ZonedDateTime;
import java.util.List;

@Builder(toBuilder = true)
public record AvailabilityRequest(
        ZonedDateTime startTime,
        ZonedDateTime endTime,
        List<String> usernames, // Users to check availability for
        Integer durationMinutes // Optional: for smart suggestions
) {} 