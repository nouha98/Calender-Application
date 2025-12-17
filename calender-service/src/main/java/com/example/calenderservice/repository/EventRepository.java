package com.example.calenderservice.repository;

import com.example.calenderservice.entity.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Long> {
    Optional<Event> findByShareToken(String shareToken);

    @Query("SELECT e FROM Event e WHERE e.createdBy = :username AND e.startTime < :end AND e.endTime > :start")
    List<Event> findEventsForUserInDateRange(
            @Param("username") String username,
            @Param("start") ZonedDateTime start,
            @Param("end") ZonedDateTime end
    );

    @Query("""
            SELECT e FROM Event e
            WHERE e.createdBy = :username AND (
                    (e.recurrence = 'NONE' AND e.masterId IS NULL AND e.startTime BETWEEN :start AND :end)
                 OR (e.recurrence <> 'NONE' AND (e.recurrenceEnd IS NULL OR e.recurrenceEnd >= :start))
                 OR (e.masterId IS NOT NULL AND e.startTime BETWEEN :start AND :end)
            )
            """)
    List<Event> findForUserRecurringOrRange(
            @Param("username") String username,
            @Param("start") ZonedDateTime start,
            @Param("end") ZonedDateTime end);

    @Query("""
            SELECT e FROM Event e
            WHERE (
                e.createdBy = :username OR
                e.id IN (SELECT c.event.id FROM EventCollaborator c WHERE c.user.username = :username) OR
                e.masterId IN (SELECT c.event.id FROM EventCollaborator c WHERE c.user.username = :username)
            ) AND (
                (e.recurrence = 'NONE' AND e.startTime < :end AND e.endTime > :start) OR
                (e.recurrence <> 'NONE' AND e.masterId IS NULL AND (e.recurrenceEnd IS NULL OR e.recurrenceEnd >= :start)) OR
                (e.masterId IS NOT NULL AND e.startTime < :end AND e.endTime > :start)
            )
            """)
    List<Event> findForUserOrCollaborator(
            @Param("username") String username,
            @Param("start") ZonedDateTime start,
            @Param("end") ZonedDateTime end);

    // New query to include events from shared calendars
    @Query("""
            SELECT e FROM Event e
            WHERE (
                e.createdBy = :username OR
                e.id IN (SELECT c.event.id FROM EventCollaborator c WHERE c.user.username = :username) OR
                e.masterId IN (SELECT c.event.id FROM EventCollaborator c WHERE c.user.username = :username) OR
                e.createdBy IN (
                    SELECT cs.owner.username FROM CalendarShare cs 
                    WHERE cs.sharedWith.username = :username AND cs.status = 'ACCEPTED'
                )
            ) AND (
                (e.recurrence = 'NONE' AND e.startTime < :end AND e.endTime > :start) OR
                (e.recurrence <> 'NONE' AND e.masterId IS NULL AND (e.recurrenceEnd IS NULL OR e.recurrenceEnd >= :start)) OR
                (e.masterId IS NOT NULL AND e.startTime < :end AND e.endTime > :start)
            )
            """)
    List<Event> findForUserOrCollaboratorOrSharedCalendars(
            @Param("username") String username,
            @Param("start") ZonedDateTime start,
            @Param("end") ZonedDateTime end);
}
