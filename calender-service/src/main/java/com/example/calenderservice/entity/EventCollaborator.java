package com.example.calenderservice.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "event_collaborators", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"event_id", "user_id"})
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class EventCollaborator {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id")
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PermissionRole role = PermissionRole.VIEWER;
} 