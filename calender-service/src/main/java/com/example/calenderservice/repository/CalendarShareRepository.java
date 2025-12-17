package com.example.calenderservice.repository;

import com.example.calenderservice.entity.CalendarShare;
import com.example.calenderservice.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CalendarShareRepository extends JpaRepository<CalendarShare, Long> {

    // Find all calendars shared BY a user
    List<CalendarShare> findByOwner(User owner);

    // Find all calendars shared WITH a user (accepted shares)
    @Query("SELECT cs FROM CalendarShare cs WHERE cs.sharedWith = :user AND cs.status = 'ACCEPTED'")
    List<CalendarShare> findAcceptedSharesForUser(@Param("user") User user);

    // Find all pending invites for a user (by email or user ID)
    @Query("SELECT cs FROM CalendarShare cs WHERE (cs.sharedWith = :user OR cs.sharedEmail = :email) AND cs.status = 'PENDING'")
    List<CalendarShare> findPendingInvitesForUser(@Param("user") User user, @Param("email") String email);

    // Find share by invitation token
    Optional<CalendarShare> findByInviteToken(String inviteToken);

    // Find existing share between two users
    @Query("SELECT cs FROM CalendarShare cs WHERE cs.owner = :owner AND (cs.sharedWith = :sharedWith OR cs.sharedEmail = :email)")
    Optional<CalendarShare> findExistingShare(@Param("owner") User owner, @Param("sharedWith") User sharedWith, @Param("email") String email);

    // Check if user has access to owner's calendar (for permission checking)
    @Query("SELECT cs FROM CalendarShare cs WHERE cs.owner = :owner AND cs.sharedWith = :user AND cs.status = 'ACCEPTED'")
    Optional<CalendarShare> findAcceptedShareBetweenUsers(@Param("owner") User owner, @Param("user") User user);

    // Find all users who have access to a specific user's calendar
    @Query("SELECT cs FROM CalendarShare cs WHERE cs.owner = :owner AND cs.status = 'ACCEPTED'")
    List<CalendarShare> findAllAcceptedSharesForOwner(@Param("owner") User owner);
} 