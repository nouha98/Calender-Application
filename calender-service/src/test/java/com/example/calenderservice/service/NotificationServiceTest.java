package com.example.calenderservice.service;

import com.example.calenderservice.Dto.NotificationDto;
import com.example.calenderservice.entity.CalendarShare;
import com.example.calenderservice.entity.Notification;
import com.example.calenderservice.entity.User;
import com.example.calenderservice.repository.NotificationRepository;
import com.example.calenderservice.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.EntityNotFoundException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepo;

    @Mock
    private UserRepository userRepo;

    @InjectMocks
    private NotificationService notificationService;

    private User currentUser;
    private User otherUser;

    @BeforeEach
    void setUp() {
        currentUser = new User();
        currentUser.setId(1L);
        currentUser.setUsername("currentuser");
        currentUser.setEmail("current@example.com");

        otherUser = new User();
        otherUser.setId(2L);
        otherUser.setUsername("otheruser");
        otherUser.setEmail("other@example.com");
    }

    @Test
    void createCalendarShareInvite_ShouldCreateNotification() {
        // Given
        CalendarShare share = new CalendarShare();
        share.setOwner(currentUser);
        share.setSharedWith(otherUser);
        share.setPermission(CalendarShare.SharePermission.VIEW_ONLY);
        share.setInviteToken("token123");

        when(notificationRepo.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        notificationService.createCalendarShareInvite(otherUser, share);

        // Then
        verify(notificationRepo).save(argThat(notification -> 
            notification.getUser().equals(otherUser) &&
            notification.getType() == Notification.NotificationType.CALENDAR_SHARE_INVITE &&
            notification.getTitle().equals("Calendar Share Invitation") &&
            notification.getMessage().contains("currentuser")
        ));
    }

    @Test
    void createCalendarShareAccepted_ShouldCreateNotification() {
        // Given
        CalendarShare share = new CalendarShare();
        share.setOwner(currentUser);
        share.setSharedWith(otherUser);

        when(notificationRepo.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        notificationService.createCalendarShareAccepted(currentUser, share);

        // Then
        verify(notificationRepo).save(argThat(notification -> 
            notification.getUser().equals(currentUser) &&
            notification.getType() == Notification.NotificationType.CALENDAR_SHARE_ACCEPTED &&
            notification.getTitle().equals("Calendar Share Accepted") &&
            notification.getMessage().contains("otheruser")
        ));
    }

    @Test
    void createCalendarShareDeclined_ShouldCreateNotification() {
        // Given
        CalendarShare share = new CalendarShare();
        share.setOwner(currentUser);
        share.setSharedWith(otherUser);
        share.setSharedEmail("other@example.com");

        when(notificationRepo.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        notificationService.createCalendarShareDeclined(currentUser, share);

        // Then
        verify(notificationRepo).save(argThat(notification -> 
            notification.getUser().equals(currentUser) &&
            notification.getType() == Notification.NotificationType.CALENDAR_SHARE_DECLINED &&
            notification.getTitle().equals("Calendar Share Declined") &&
            notification.getMessage().contains("other@example.com")
        ));
    }

    @Test
    void createCalendarShareDeclined_WithEmailOnly_ShouldShowEmail() {
        // Given
        CalendarShare share = new CalendarShare();
        share.setOwner(currentUser);
        share.setSharedEmail("unknown@example.com");

        when(notificationRepo.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        notificationService.createCalendarShareDeclined(currentUser, share);

        // Then
        verify(notificationRepo).save(argThat(notification -> 
            notification.getUser().equals(currentUser) &&
            notification.getMessage().contains("unknown@example.com")
        ));
    }

    @Test
    void createCalendarShareDeclined_WithNoEmailOrUser_ShouldShowGenericMessage() {
        // Given
        CalendarShare share = new CalendarShare();
        share.setOwner(currentUser);

        when(notificationRepo.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        notificationService.createCalendarShareDeclined(currentUser, share);

        // Then
        verify(notificationRepo).save(argThat(notification -> 
            notification.getUser().equals(currentUser) &&
            notification.getMessage().contains("the recipient")
        ));
    }

    @Test
    void getMyNotifications_ShouldReturnNotifications() {
        // Given
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        Authentication auth = new UsernamePasswordAuthenticationToken("currentuser", null);
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        when(userRepo.findByUsername("currentuser")).thenReturn(Optional.of(currentUser));
        
        List<Notification> mockNotifications = Arrays.asList(
            createMockNotification(1L, "Test 1"),
            createMockNotification(2L, "Test 2")
        );
        when(notificationRepo.findByUserOrderByCreatedAtDesc(currentUser)).thenReturn(mockNotifications);

        // When
        List<NotificationDto> result = notificationService.getMyNotifications();

        // Then
        assertEquals(2, result.size());
        assertEquals("Test 1", result.get(0).title());
        assertEquals("Test 2", result.get(1).title());
    }

    @Test
    void getUnreadCount_ShouldReturnCount() {
        // Given
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        Authentication auth = new UsernamePasswordAuthenticationToken("currentuser", null);
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        when(userRepo.findByUsername("currentuser")).thenReturn(Optional.of(currentUser));
        when(notificationRepo.countUnreadForUser(currentUser)).thenReturn(5L);

        // When
        long count = notificationService.getUnreadCount();

        // Then
        assertEquals(5L, count);
    }

    @Test
    void markAsRead_ShouldUpdateNotification() {
        // Given
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        Authentication auth = new UsernamePasswordAuthenticationToken("currentuser", null);
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        when(userRepo.findByUsername("currentuser")).thenReturn(Optional.of(currentUser));
        
        Notification notification = createMockNotification(1L, "Test");
        when(notificationRepo.findById(1L)).thenReturn(Optional.of(notification));
        when(notificationRepo.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        notificationService.markAsRead(1L);

        // Then
        verify(notificationRepo).save(argThat(n -> n.isRead()));
    }

    @Test
    void markAsRead_WithNonexistentNotification_ShouldThrowException() {
        // Given
        when(notificationRepo.findById(999L)).thenReturn(Optional.empty());

        // When & Then
        assertThrows(EntityNotFoundException.class, () -> {
            notificationService.markAsRead(999L);
        });
    }

    @Test
    void markAsRead_WithWrongUser_ShouldThrowException() {
        // Given
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        Authentication auth = new UsernamePasswordAuthenticationToken("currentuser", null);
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        when(userRepo.findByUsername("currentuser")).thenReturn(Optional.of(currentUser));
        
        Notification notification = createMockNotification(1L, "Test");
        notification.setUser(otherUser); // Different user owns this notification
        when(notificationRepo.findById(1L)).thenReturn(Optional.of(notification));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            notificationService.markAsRead(1L);
        });
    }

    @Test
    void getUnreadNotifications_ShouldReturnUnreadOnly() {
        // Given
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        Authentication auth = new UsernamePasswordAuthenticationToken("currentuser", null);
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        when(userRepo.findByUsername("currentuser")).thenReturn(Optional.of(currentUser));
        
        Notification unreadNotification = createMockNotification(1L, "Unread");
        unreadNotification.setRead(false);
        
        List<Notification> unreadNotifications = Arrays.asList(unreadNotification);
        when(notificationRepo.findByUserAndIsReadFalseOrderByCreatedAtDesc(currentUser))
                .thenReturn(unreadNotifications);

        // When
        List<NotificationDto> result = notificationService.getUnreadNotifications();

        // Then
        assertEquals(1, result.size());
        assertEquals("Unread", result.get(0).title());
        assertFalse(result.get(0).isRead());
        verify(notificationRepo).findByUserAndIsReadFalseOrderByCreatedAtDesc(currentUser);
    }

    @Test
    void markAllAsRead_ShouldUpdateAllUnreadNotifications() {
        // Given
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        Authentication auth = new UsernamePasswordAuthenticationToken("currentuser", null);
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        when(userRepo.findByUsername("currentuser")).thenReturn(Optional.of(currentUser));
        
        Notification unread1 = createMockNotification(1L, "Unread 1");
        Notification unread2 = createMockNotification(2L, "Unread 2");
        unread1.setRead(false);
        unread2.setRead(false);
        
        List<Notification> unreadNotifications = Arrays.asList(unread1, unread2);
        when(notificationRepo.findByUserAndIsReadFalseOrderByCreatedAtDesc(currentUser))
                .thenReturn(unreadNotifications);
        when(notificationRepo.saveAll(anyList())).thenReturn(unreadNotifications);

        // When
        notificationService.markAllAsRead();

        // Then
        verify(notificationRepo).findByUserAndIsReadFalseOrderByCreatedAtDesc(currentUser);
        verify(notificationRepo).saveAll(argThat(notifications -> {
            List<Notification> notificationList = (List<Notification>) notifications;
            return notificationList.size() == 2 && 
                   notificationList.stream().allMatch(n -> n.isRead() && n.getReadAt() != null);
        }));
    }

    @Test
    void markAllAsRead_WithNoUnreadNotifications_ShouldDoNothing() {
        // Given
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        Authentication auth = new UsernamePasswordAuthenticationToken("currentuser", null);
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        when(userRepo.findByUsername("currentuser")).thenReturn(Optional.of(currentUser));
        
        when(notificationRepo.findByUserAndIsReadFalseOrderByCreatedAtDesc(currentUser))
                .thenReturn(Arrays.asList()); // No unread notifications

        // When
        notificationService.markAllAsRead();

        // Then
        verify(notificationRepo).findByUserAndIsReadFalseOrderByCreatedAtDesc(currentUser);
        verify(notificationRepo).saveAll(Arrays.asList()); // Empty list
    }

    @Test
    void getCurrentUser_WithNonexistentUser_ShouldThrowException() {
        // Given
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        Authentication auth = new UsernamePasswordAuthenticationToken("nonexistent", null);
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        when(userRepo.findByUsername("nonexistent")).thenReturn(Optional.empty());

        // When & Then
        assertThrows(EntityNotFoundException.class, () -> {
            notificationService.getMyNotifications();
        });
    }

    @Test
    void getMyNotifications_WithEmptyList_ShouldReturnEmptyList() {
        // Given
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        Authentication auth = new UsernamePasswordAuthenticationToken("currentuser", null);
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        when(userRepo.findByUsername("currentuser")).thenReturn(Optional.of(currentUser));
        when(notificationRepo.findByUserOrderByCreatedAtDesc(currentUser)).thenReturn(Arrays.asList());

        // When
        List<NotificationDto> result = notificationService.getMyNotifications();

        // Then
        assertEquals(0, result.size());
    }

    @Test
    void getUnreadNotifications_WithEmptyList_ShouldReturnEmptyList() {
        // Given
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        Authentication auth = new UsernamePasswordAuthenticationToken("currentuser", null);
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        when(userRepo.findByUsername("currentuser")).thenReturn(Optional.of(currentUser));
        when(notificationRepo.findByUserAndIsReadFalseOrderByCreatedAtDesc(currentUser))
                .thenReturn(Arrays.asList());

        // When
        List<NotificationDto> result = notificationService.getUnreadNotifications();

        // Then
        assertEquals(0, result.size());
    }

    @Test
    void createCalendarShareDeclined_WithNullSharedEmail_ShouldUseGenericMessage() {
        // Given
        CalendarShare share = new CalendarShare();
        share.setOwner(currentUser);
        share.setSharedWith(null);
        share.setSharedEmail(null);

        when(notificationRepo.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        notificationService.createCalendarShareDeclined(currentUser, share);

        // Then
        verify(notificationRepo).save(argThat(notification -> 
            notification.getUser().equals(currentUser) &&
            notification.getType() == Notification.NotificationType.CALENDAR_SHARE_DECLINED &&
            notification.getMessage().contains("the recipient")
        ));
    }

    @Test
    void mapToDto_ShouldMapAllFields() {
        // Given
        Notification notification = createMockNotification(1L, "Test Title");
        notification.setType(Notification.NotificationType.EVENT_REMINDER);
        notification.setMessage("Test Message");
        notification.setActionUrl("/test/url");
        notification.setRelatedId(123L);
        notification.setRead(true);
        notification.setReadAt(OffsetDateTime.now());

        // When - Call a method that uses mapToDto internally
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        Authentication auth = new UsernamePasswordAuthenticationToken("currentuser", null);
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        when(userRepo.findByUsername("currentuser")).thenReturn(Optional.of(currentUser));
        when(notificationRepo.findByUserOrderByCreatedAtDesc(currentUser))
                .thenReturn(Arrays.asList(notification));

        List<NotificationDto> result = notificationService.getMyNotifications();

        // Then
        assertEquals(1, result.size());
        NotificationDto dto = result.get(0);
        assertEquals(1L, dto.id());
        assertEquals("Test Title", dto.title());
        assertEquals("Test Message", dto.message());
        assertEquals("/test/url", dto.actionUrl());
        assertEquals(123L, dto.relatedId());
        assertEquals(Notification.NotificationType.EVENT_REMINDER, dto.type());
        assertTrue(dto.isRead());
        assertNotNull(dto.readAt());
        assertNotNull(dto.createdAt());
    }

    private Notification createMockNotification(Long id, String title) {
        Notification notification = new Notification();
        notification.setId(id);
        notification.setUser(currentUser);
        notification.setTitle(title);
        notification.setMessage("Test message");
        notification.setType(Notification.NotificationType.CALENDAR_SHARE_INVITE);
        notification.setRead(false);
        notification.setCreatedAt(OffsetDateTime.now());
        return notification;
    }
} 