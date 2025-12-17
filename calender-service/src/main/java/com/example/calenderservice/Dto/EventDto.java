package com.example.calenderservice.Dto;

import java.time.ZonedDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;
import com.example.calenderservice.entity.RecurrenceRule;
import com.example.calenderservice.Dto.TagDto;

@Builder(toBuilder = true)
public record EventDto(
    Long id,
    String title,
    String description,
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ssXXX")
    java.time.ZonedDateTime startTime,
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ssXXX")
    java.time.ZonedDateTime endTime,
    TagDto tag,
    com.example.calenderservice.entity.RecurrenceRule recurrence,
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ssXXX")
    java.time.ZonedDateTime recurrenceEnd,
    Long masterId,
    String shareToken,
    String location,
    String createdBy,
    // Shared calendar metadata
    String ownerUsername, // The username of the calendar owner (may be different from createdBy for shared calendars)
    Boolean isFromSharedCalendar, // True if this event comes from a shared calendar
    String sharedCalendarColor // Color assigned to the shared calendar for UI display
) {
}

