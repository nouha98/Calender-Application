package com.example.calenderservice.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.OffsetDateTime;

@Entity
@Table(name = "calendar_shares")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CalendarShare {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner; // User who owns the calendar

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shared_with_id")
    private User sharedWith; // User the calendar is shared with (null if pending by email)

    @Column(name = "shared_email")
    private String sharedEmail; // Email for pending invitations

    @Enumerated(EnumType.STRING)
    @Column(name = "permission", nullable = false)
    private SharePermission permission;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ShareStatus status = ShareStatus.PENDING;

    @Column(name = "color")
    private String color; // Color for this shared calendar in the UI

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "accepted_at")
    private OffsetDateTime acceptedAt;

    @Column(name = "invite_token")
    private String inviteToken; // Unique token for email invitations

    @PrePersist
    protected void onCreate() {
        createdAt = OffsetDateTime.now();
        if (inviteToken == null) {
            inviteToken = java.util.UUID.randomUUID().toString();
        }
    }

    public enum SharePermission {
        VIEW_ONLY, EDIT
    }

    public enum ShareStatus {
        PENDING, ACCEPTED, DECLINED, REVOKED
    }
} 