package com.example.calenderservice.repository;

import com.example.calenderservice.entity.EventCollaborator;
import com.example.calenderservice.entity.PermissionRole;
import com.example.calenderservice.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EventCollaboratorRepository extends JpaRepository<EventCollaborator, Long> {
    Optional<EventCollaborator> findByEventIdAndUser(Long eventId, User user);
    boolean existsByEventIdAndUserUsername(Long eventId, String username);
    boolean existsByEventIdAndUserUsernameAndRole(Long eventId, String username, PermissionRole role);
} 