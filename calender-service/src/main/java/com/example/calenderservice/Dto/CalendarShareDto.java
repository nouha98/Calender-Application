package com.example.calenderservice.Dto;

import com.example.calenderservice.entity.CalendarShare;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;

import java.time.OffsetDateTime;

@Builder(toBuilder = true)
public record CalendarShareDto(
        Long id,
        String ownerUsername,
        String ownerEmail,
        String sharedWithUsername,
        String sharedWithEmail,
        String sharedEmail, // For pending invites
        CalendarShare.SharePermission permission,
        CalendarShare.ShareStatus status,
        String color,
        OffsetDateTime createdAt,
        OffsetDateTime acceptedAt,
        String inviteToken
) {
    @JsonCreator
    public CalendarShareDto(
            @JsonProperty("id") Long id,
            @JsonProperty("ownerUsername") String ownerUsername,
            @JsonProperty("ownerEmail") String ownerEmail,
            @JsonProperty("sharedWithUsername") String sharedWithUsername,
            @JsonProperty("sharedWithEmail") String sharedWithEmail,
            @JsonProperty("sharedEmail") String sharedEmail,
            @JsonProperty("permission") CalendarShare.SharePermission permission,
            @JsonProperty("status") CalendarShare.ShareStatus status,
            @JsonProperty("color") String color,
            @JsonProperty("createdAt") OffsetDateTime createdAt,
            @JsonProperty("acceptedAt") OffsetDateTime acceptedAt,
            @JsonProperty("inviteToken") String inviteToken
    ) {
        this.id = id;
        this.ownerUsername = ownerUsername;
        this.ownerEmail = ownerEmail;
        this.sharedWithUsername = sharedWithUsername;
        this.sharedWithEmail = sharedWithEmail;
        this.sharedEmail = sharedEmail;
        this.permission = permission;
        this.status = status;
        this.color = color;
        this.createdAt = createdAt;
        this.acceptedAt = acceptedAt;
        this.inviteToken = inviteToken;
    }
} 