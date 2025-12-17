package com.example.calenderservice.Dto;

import com.example.calenderservice.entity.Notification;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;

import java.time.OffsetDateTime;

@Builder(toBuilder = true)
public record NotificationDto(
        Long id,
        Notification.NotificationType type,
        String title,
        String message,
        boolean isRead,
        String actionUrl,
        Long relatedId,
        OffsetDateTime createdAt,
        OffsetDateTime readAt
) {
    @JsonCreator
    public NotificationDto(
            @JsonProperty("id") Long id,
            @JsonProperty("type") Notification.NotificationType type,
            @JsonProperty("title") String title,
            @JsonProperty("message") String message,
            @JsonProperty("isRead") boolean isRead,
            @JsonProperty("actionUrl") String actionUrl,
            @JsonProperty("relatedId") Long relatedId,
            @JsonProperty("createdAt") OffsetDateTime createdAt,
            @JsonProperty("readAt") OffsetDateTime readAt
    ) {
        this.id = id;
        this.type = type;
        this.title = title;
        this.message = message;
        this.isRead = isRead;
        this.actionUrl = actionUrl;
        this.relatedId = relatedId;
        this.createdAt = createdAt;
        this.readAt = readAt;
    }
} 