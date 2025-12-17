package com.example.calenderservice.repository;

import com.example.calenderservice.entity.Notification;
import com.example.calenderservice.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    // Find all notifications for a user, ordered by creation date (newest first)
    List<Notification> findByUserOrderByCreatedAtDesc(User user);

    // Find unread notifications for a user
    List<Notification> findByUserAndIsReadFalseOrderByCreatedAtDesc(User user);

    // Find notifications by type for a user
    List<Notification> findByUserAndTypeOrderByCreatedAtDesc(User user, Notification.NotificationType type);

    // Count unread notifications for a user
    @Query("SELECT COUNT(n) FROM Notification n WHERE n.user = :user AND n.isRead = false")
    long countUnreadForUser(@Param("user") User user);

    // Find notification by related entity ID and type
    @Query("SELECT n FROM Notification n WHERE n.user = :user AND n.relatedId = :relatedId AND n.type = :type")
    List<Notification> findByUserAndRelatedIdAndType(@Param("user") User user, @Param("relatedId") Long relatedId, @Param("type") Notification.NotificationType type);
} 