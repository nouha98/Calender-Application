package com.example.calenderservice.Dto;

import com.example.calenderservice.entity.CalendarShare;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;

public record ShareCalendarRequest(
        @Email(message = "Valid email is required")
        String email,
        
        String username, // Optional: can invite by username instead of email
        
        @NotNull(message = "Permission level is required")
        CalendarShare.SharePermission permission,
        
        String color // Optional: custom color for this shared calendar
) {
} 