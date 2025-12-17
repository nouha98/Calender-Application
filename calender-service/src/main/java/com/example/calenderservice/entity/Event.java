package com.example.calenderservice.entity;

import java.time.ZonedDateTime;

import com.example.calenderservice.entity.Tag;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(
    name = "events",
    uniqueConstraints = {
        @UniqueConstraint(columnNames = {"master_id", "start_time"}) // optional if materializing recurring events
    }
)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "title")
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "start_time")
    private ZonedDateTime startTime;

    @Column(name = "end_time")
    private ZonedDateTime endTime;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tag_id")
    private Tag tag;          // nullable (event without tag)

    @Column(name = "created_by", nullable = false)
    private String createdBy;

    // 🔁 Recurrence Fields
    @Enumerated(EnumType.STRING)
    @Column(name = "recurrence", nullable = false)
    private RecurrenceRule recurrence = RecurrenceRule.NONE;

    @Column(name = "recurrence_end")
    private ZonedDateTime recurrenceEnd;

    // Optional: if materializing instances of recurring events
    @Column(name = "master_id")
    private Long masterId; // null for root/original event

    // 📤 Sharing Fields
    @Column(name = "share_token", unique = true, length = 36)
    private String shareToken; // UUID string, nullable until generated

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true)
    private java.util.Set<EventCollaborator> collaborators = new java.util.HashSet<>();

    @Column(name = "location", columnDefinition = "TEXT")
    private String location; // Optional location field
}
// public enum RecurrenceRule { NONE, DAILY, WEEKLY, MONTHLY }