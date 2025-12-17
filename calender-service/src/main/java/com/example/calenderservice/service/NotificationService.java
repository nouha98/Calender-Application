package com.example.calenderservice.service;

import com.example.calenderservice.Dto.NotificationDto;
import com.example.calenderservice.entity.*;
import com.example.calenderservice.repository.NotificationRepository;
import com.example.calenderservice.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class NotificationService {

    private final NotificationRepository notificationRepo;
    private final UserRepository userRepo;

    private User getCurrentUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepo.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
    }

    public void createCalendarShareInvite(User targetUser, CalendarShare share) {
        Notification notification = new Notification();
        notification.setUser(targetUser);
        notification.setType(Notification.NotificationType.CALENDAR_SHARE_INVITE);
        notification.setTitle("Calendar Share Invitation");
        notification.setMessage(String.format("%s has shared their calendar with you with %s permissions", 
                share.getOwner().getUsername(), 
                share.getPermission().name().toLowerCase().replace("_", " ")));
        notification.setActionUrl("/calendar/invites?token=" + share.getInviteToken());
        notification.setRelatedId(share.getId());
        
        notificationRepo.save(notification);
    }

    public void createCalendarShareAccepted(User owner, CalendarShare share) {
        Notification notification = new Notification();
        notification.setUser(owner);
        notification.setType(Notification.NotificationType.CALENDAR_SHARE_ACCEPTED);
        notification.setTitle("Calendar Share Accepted");
        notification.setMessage(String.format("%s has accepted your calendar share invitation", 
                share.getSharedWith().getUsername()));
        notification.setRelatedId(share.getId());
        
        notificationRepo.save(notification);
    }

    public void createCalendarShareDeclined(User owner, CalendarShare share) {
        Notification notification = new Notification();
        notification.setUser(owner);
        notification.setType(Notification.NotificationType.CALENDAR_SHARE_DECLINED);
        notification.setTitle("Calendar Share Declined");
        notification.setMessage(String.format("Your calendar share invitation was declined by %s", 
                share.getSharedEmail() != null ? share.getSharedEmail() : "the recipient"));
        notification.setRelatedId(share.getId());
        
        notificationRepo.save(notification);
    }

    public List<NotificationDto> getMyNotifications() {
        User currentUser = getCurrentUser();
        List<Notification> notifications = notificationRepo.findByUserOrderByCreatedAtDesc(currentUser);
        return notifications.stream().map(this::mapToDto).toList();
    }

    public List<NotificationDto> getUnreadNotifications() {
        User currentUser = getCurrentUser();
        List<Notification> notifications = notificationRepo.findByUserAndIsReadFalseOrderByCreatedAtDesc(currentUser);
        return notifications.stream().map(this::mapToDto).toList();
    }

    public long getUnreadCount() {
        User currentUser = getCurrentUser();
        return notificationRepo.countUnreadForUser(currentUser);
    }

    public void markAsRead(Long notificationId) {
        Notification notification = notificationRepo.findById(notificationId)
                .orElseThrow(() -> new EntityNotFoundException("Notification not found"));
        
        User currentUser = getCurrentUser();
        if (!notification.getUser().equals(currentUser)) {
            throw new IllegalArgumentException("Cannot access this notification");
        }

        notification.setRead(true);
        notification.setReadAt(OffsetDateTime.now());
        notificationRepo.save(notification);
    }

    public void markAllAsRead() {
        User currentUser = getCurrentUser();
        List<Notification> unread = notificationRepo.findByUserAndIsReadFalseOrderByCreatedAtDesc(currentUser);
        
        unread.forEach(notification -> {
            notification.setRead(true);
            notification.setReadAt(OffsetDateTime.now());
        });
        
        notificationRepo.saveAll(unread);
    }

    private NotificationDto mapToDto(Notification notification) {
        return NotificationDto.builder()
                .id(notification.getId())
                .type(notification.getType())
                .title(notification.getTitle())
                .message(notification.getMessage())
                .isRead(notification.isRead())
                .actionUrl(notification.getActionUrl())
                .relatedId(notification.getRelatedId())
                .createdAt(notification.getCreatedAt())
                .readAt(notification.getReadAt())
                .build();
    }
} 