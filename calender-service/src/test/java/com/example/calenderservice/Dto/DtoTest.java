
package com.example.calenderservice.Dto;

import org.junit.jupiter.api.Test;

import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.*;

class DtoTest {

    @Test
    void eventDto_ShouldHaveProperEqualsAndHashCode() {
        ZonedDateTime now = ZonedDateTime.now();
        TagDto tag = new TagDto(1L, "Test Tag", "#ff0000");
        
        EventDto dto1 = new EventDto(
            1L, "Title", "Description", now, now.plusHours(1), 
            tag, com.example.calenderservice.entity.RecurrenceRule.NONE, 
            null, null, null, "location", "user",
            "user", false, null  // Added new fields: ownerUsername, isFromSharedCalendar, sharedCalendarColor
        );
        
        EventDto dto2 = new EventDto(
            1L, "Title", "Description", now, now.plusHours(1), 
            tag, com.example.calenderservice.entity.RecurrenceRule.NONE, 
            null, null, null, "location", "user",
            "user", false, null  // Added new fields: ownerUsername, isFromSharedCalendar, sharedCalendarColor
        );

        assertEquals(dto1, dto2);
        assertEquals(dto1.hashCode(), dto2.hashCode());
    }

    @Test
    void tagDto_ShouldHaveProperEqualsAndHashCode() {
        TagDto tag1 = new TagDto(1L, "Work", "#ff0000");
        TagDto tag2 = new TagDto(1L, "Work", "#ff0000");

        assertEquals(tag1, tag2);
        assertEquals(tag1.hashCode(), tag2.hashCode());
    }

    @Test
    void calendarShareDto_ShouldWorkWithAllFields() {
        CalendarShareDto dto = CalendarShareDto.builder()
                .id(1L)
                .ownerUsername("owner")
                .sharedWithUsername("shared")
                .sharedEmail("test@example.com")
                .permission(com.example.calenderservice.entity.CalendarShare.SharePermission.VIEW_ONLY)
                .status(com.example.calenderservice.entity.CalendarShare.ShareStatus.PENDING)
                .color("#ff0000")
                .build();

        assertNotNull(dto);
        assertEquals(1L, dto.id());
        assertEquals("owner", dto.ownerUsername());
        assertEquals("shared", dto.sharedWithUsername());
        assertEquals("test@example.com", dto.sharedEmail());
        assertEquals("#ff0000", dto.color());
    }

    @Test
    void notificationDto_ShouldWorkWithAllFields() {
        NotificationDto dto = NotificationDto.builder()
                .id(1L)
                .type(com.example.calenderservice.entity.Notification.NotificationType.CALENDAR_SHARE_INVITE)
                .title("Test Notification")
                .message("Test message")
                .isRead(false)
                .actionUrl("/accept-invite")
                .relatedId(1L)
                .build();

        assertNotNull(dto);
        assertEquals(1L, dto.id());
        assertEquals("Test Notification", dto.title());
        assertEquals("Test message", dto.message());
        assertFalse(dto.isRead());
        assertEquals("/accept-invite", dto.actionUrl());
        assertEquals(1L, dto.relatedId());
    }
}
