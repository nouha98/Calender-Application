package com.example.calenderservice.service;

import com.example.calenderservice.Dto.CalendarShareDto;
import com.example.calenderservice.Dto.ShareCalendarRequest;
import com.example.calenderservice.entity.CalendarShare;
import com.example.calenderservice.entity.User;
import com.example.calenderservice.repository.CalendarShareRepository;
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

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.assertThat;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

@ExtendWith(MockitoExtension.class)
class CalendarShareServiceTest {

    @Mock
    private CalendarShareRepository shareRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private CalendarShareService shareService;

    private User owner;
    private User sharedUser;

    @BeforeEach
    void setUp() {
        owner = new User();
        owner.setId(1L);
        owner.setUsername("owner");
        owner.setEmail("owner@example.com");

        sharedUser = new User();
        sharedUser.setId(2L);
        sharedUser.setUsername("shared");
        sharedUser.setEmail("shared@example.com");
    }

    @Test
    void shareCalendar_WithValidEmail_ShouldCreateShare() {
        // Given
        ShareCalendarRequest request = new ShareCalendarRequest("shared@example.com", null, CalendarShare.SharePermission.VIEW_ONLY, "#FF0000");
        
        when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
        when(userRepository.findByEmail("shared@example.com")).thenReturn(Optional.of(sharedUser));
        when(shareRepository.findExistingShare(owner, sharedUser, "shared@example.com")).thenReturn(Optional.empty());
        
        CalendarShare savedShare = new CalendarShare();
        savedShare.setId(1L);
        savedShare.setOwner(owner);
        savedShare.setSharedWith(sharedUser);
        savedShare.setPermission(CalendarShare.SharePermission.VIEW_ONLY);
        savedShare.setStatus(CalendarShare.ShareStatus.PENDING);
        savedShare.setColor("#FF0000");
        
        when(shareRepository.save(any(CalendarShare.class))).thenReturn(savedShare);

        // Authenticate and mock getCurrentUser()
        SecurityContextHolder.setContext(createSecurityContext("owner"));
        when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));

        // When
        CalendarShareDto result = shareService.shareCalendar(request);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.sharedWithUsername()).isEqualTo("shared");
        verify(shareRepository).save(any(CalendarShare.class));
        verify(notificationService).createCalendarShareInvite(any(User.class), any(CalendarShare.class));
    }

    @Test
    void hasViewAccess_ForOwnCalendar_ShouldReturnTrue() {
        // Given
        SecurityContextHolder.setContext(createSecurityContext("owner"));

        // When
        boolean hasAccess = shareService.hasViewAccess(owner, owner);

        // Then
        assertTrue(hasAccess);
        // No repository interactions needed for own calendar
    }

    @Test
    void hasViewAccess_ForSharedCalendar_ShouldReturnTrue() {
        // Given
        CalendarShare share = new CalendarShare();
        share.setOwner(owner);
        share.setSharedWith(sharedUser);
        share.setPermission(CalendarShare.SharePermission.VIEW_ONLY);
        share.setStatus(CalendarShare.ShareStatus.ACCEPTED);

        when(shareRepository.findAcceptedShareBetweenUsers(owner, sharedUser))
            .thenReturn(Optional.of(share));

        SecurityContextHolder.setContext(createSecurityContext("shared"));

        // When
        boolean hasAccess = shareService.hasViewAccess(owner, sharedUser);

        // Then
        assertTrue(hasAccess);
        verify(shareRepository).findAcceptedShareBetweenUsers(owner, sharedUser);
    }

    @Test
    void hasViewAccess_ForNonSharedCalendar_ShouldReturnFalse() {
        // Given
        User otherUser = new User();
        otherUser.setUsername("other");
        
        when(shareRepository.findAcceptedShareBetweenUsers(owner, otherUser))
            .thenReturn(Optional.empty());

        SecurityContextHolder.setContext(createSecurityContext("other"));

        // When
        boolean hasAccess = shareService.hasViewAccess(owner, otherUser);

        // Then
        assertFalse(hasAccess);
        verify(shareRepository).findAcceptedShareBetweenUsers(owner, otherUser);
    }

    @Test
    void hasEditAccess_ForOwnCalendar_ShouldReturnTrue() {
        // Given
        SecurityContextHolder.setContext(createSecurityContext("owner"));

        // When
        boolean hasAccess = shareService.hasEditAccess(owner, owner);

        // Then
        assertTrue(hasAccess);
        // No repository interactions needed for own calendar
    }

    @Test
    void hasEditAccess_ForSharedCalendarWithEditPermission_ShouldReturnTrue() {
        // Given
        CalendarShare share = new CalendarShare();
        share.setOwner(owner);
        share.setSharedWith(sharedUser);
        share.setPermission(CalendarShare.SharePermission.EDIT);
        share.setStatus(CalendarShare.ShareStatus.ACCEPTED);

        when(shareRepository.findAcceptedShareBetweenUsers(owner, sharedUser))
            .thenReturn(Optional.of(share));

        SecurityContextHolder.setContext(createSecurityContext("shared"));

        // When
        boolean hasAccess = shareService.hasEditAccess(owner, sharedUser);

        // Then
        assertTrue(hasAccess);
        verify(shareRepository).findAcceptedShareBetweenUsers(owner, sharedUser);
    }

    @Test
    void hasEditAccess_ForSharedCalendarWithViewPermission_ShouldReturnFalse() {
        // Given
        CalendarShare share = new CalendarShare();
        share.setOwner(owner);
        share.setSharedWith(sharedUser);
        share.setPermission(CalendarShare.SharePermission.VIEW_ONLY);
        share.setStatus(CalendarShare.ShareStatus.ACCEPTED);

        when(shareRepository.findAcceptedShareBetweenUsers(owner, sharedUser))
            .thenReturn(Optional.of(share));

        SecurityContextHolder.setContext(createSecurityContext("shared"));

        // When
        boolean hasAccess = shareService.hasEditAccess(owner, sharedUser);

        // Then
        assertFalse(hasAccess);
        verify(shareRepository).findAcceptedShareBetweenUsers(owner, sharedUser);
    }

    @Test
    void acceptInvite_WithValidToken_ShouldAcceptShare() {
        // Given
        CalendarShare share = new CalendarShare();
        share.setId(1L);
        share.setOwner(owner);
        share.setSharedWith(sharedUser);
        share.setPermission(CalendarShare.SharePermission.VIEW_ONLY);
        share.setStatus(CalendarShare.ShareStatus.PENDING);
        share.setInviteToken("valid-token");

        when(shareRepository.findByInviteToken("valid-token")).thenReturn(Optional.of(share));
        when(shareRepository.save(any(CalendarShare.class))).thenReturn(share);
        when(userRepository.findByUsername("shared")).thenReturn(Optional.of(sharedUser));

        SecurityContextHolder.setContext(createSecurityContext("shared"));

        // When
        shareService.acceptInvite("valid-token");

        // Then
        verify(shareRepository).save(argThat(s -> s.getStatus() == CalendarShare.ShareStatus.ACCEPTED));
        verify(notificationService).createCalendarShareAccepted(any(User.class), any(CalendarShare.class));
    }

    @Test
    void acceptInvite_WithInvalidToken_ShouldThrowException() {
        // Given
        when(shareRepository.findByInviteToken("invalid-token")).thenReturn(Optional.empty());
        // No need to mock userRepository since getCurrentUser() won't be called for invalid token

        SecurityContextHolder.setContext(createSecurityContext("shared"));

        // When & Then
        assertThrows(EntityNotFoundException.class, () -> {
            shareService.acceptInvite("invalid-token");
        });
    }

    @Test
    void declineInvite_WithValidToken_ShouldDeclineShare() {
        // Given
        CalendarShare share = new CalendarShare();
        share.setId(1L);
        share.setOwner(owner);
        share.setSharedWith(sharedUser);
        share.setPermission(CalendarShare.SharePermission.VIEW_ONLY);
        share.setStatus(CalendarShare.ShareStatus.PENDING);
        share.setInviteToken("valid-token");

        when(shareRepository.findByInviteToken("valid-token")).thenReturn(Optional.of(share));
        when(shareRepository.save(any(CalendarShare.class))).thenReturn(share);
        when(userRepository.findByUsername("shared")).thenReturn(Optional.of(sharedUser));

        SecurityContextHolder.setContext(createSecurityContext("shared"));

        // When
        shareService.declineInvite("valid-token");

        // Then
        verify(shareRepository).save(argThat(s -> s.getStatus() == CalendarShare.ShareStatus.DECLINED));
        verify(notificationService).createCalendarShareDeclined(any(User.class), any(CalendarShare.class));
    }

    @Test
    void getMyShares_ShouldReturnOwnerShares() {
        // Given
        CalendarShare share1 = new CalendarShare();
        share1.setId(1L);
        share1.setOwner(owner);
        share1.setSharedWith(sharedUser);
        share1.setPermission(CalendarShare.SharePermission.VIEW_ONLY);
        share1.setStatus(CalendarShare.ShareStatus.ACCEPTED);
        share1.setColor("#FF0000");

        CalendarShare share2 = new CalendarShare();
        share2.setId(2L);
        share2.setOwner(owner);
        share2.setSharedEmail("test@example.com");
        share2.setPermission(CalendarShare.SharePermission.EDIT);
        share2.setStatus(CalendarShare.ShareStatus.PENDING);
        share2.setColor("#00FF00");

        when(shareRepository.findByOwner(owner)).thenReturn(Arrays.asList(share1, share2));
        when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));

        SecurityContextHolder.setContext(createSecurityContext("owner"));

        // When
        List<CalendarShareDto> result = shareService.getMyShares();

        // Then
        assertThat(result).hasSize(2);
        assertThat(result.get(0).id()).isEqualTo(1L);
        assertThat(result.get(0).ownerUsername()).isEqualTo("owner");
        assertThat(result.get(0).sharedWithUsername()).isEqualTo("shared");
        assertThat(result.get(1).id()).isEqualTo(2L);
        assertThat(result.get(1).sharedEmail()).isEqualTo("test@example.com");
        verify(shareRepository).findByOwner(owner);
    }

    @Test
    void getSharedWithMe_ShouldReturnAcceptedShares() {
        // Given
        CalendarShare share = new CalendarShare();
        share.setId(1L);
        share.setOwner(owner);
        share.setSharedWith(sharedUser);
        share.setPermission(CalendarShare.SharePermission.VIEW_ONLY);
        share.setStatus(CalendarShare.ShareStatus.ACCEPTED);

        when(shareRepository.findAcceptedSharesForUser(sharedUser)).thenReturn(Arrays.asList(share));
        when(userRepository.findByUsername("shared")).thenReturn(Optional.of(sharedUser));

        SecurityContextHolder.setContext(createSecurityContext("shared"));

        // When
        List<CalendarShareDto> result = shareService.getSharedWithMe();

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).id()).isEqualTo(1L);
        assertThat(result.get(0).ownerUsername()).isEqualTo("owner");
        assertThat(result.get(0).status()).isEqualTo(CalendarShare.ShareStatus.ACCEPTED);
        verify(shareRepository).findAcceptedSharesForUser(sharedUser);
    }

    @Test
    void getPendingInvites_ShouldReturnPendingInvites() {
        // Given
        CalendarShare share = new CalendarShare();
        share.setId(1L);
        share.setOwner(owner);
        share.setSharedWith(sharedUser);
        share.setPermission(CalendarShare.SharePermission.EDIT);
        share.setStatus(CalendarShare.ShareStatus.PENDING);
        share.setInviteToken("pending-token");

        when(shareRepository.findPendingInvitesForUser(sharedUser, sharedUser.getEmail()))
                .thenReturn(Arrays.asList(share));
        when(userRepository.findByUsername("shared")).thenReturn(Optional.of(sharedUser));

        SecurityContextHolder.setContext(createSecurityContext("shared"));

        // When
        List<CalendarShareDto> result = shareService.getPendingInvites();

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).id()).isEqualTo(1L);
        assertThat(result.get(0).status()).isEqualTo(CalendarShare.ShareStatus.PENDING);
        assertThat(result.get(0).inviteToken()).isEqualTo("pending-token");
        verify(shareRepository).findPendingInvitesForUser(sharedUser, sharedUser.getEmail());
    }

    @Test
    void revokeShare_WithValidOwner_ShouldRevokeShare() {
        // Given
        CalendarShare share = new CalendarShare();
        share.setId(1L);
        share.setOwner(owner);
        share.setSharedWith(sharedUser);
        share.setStatus(CalendarShare.ShareStatus.ACCEPTED);

        when(shareRepository.findById(1L)).thenReturn(Optional.of(share));
        when(shareRepository.save(any(CalendarShare.class))).thenReturn(share);
        when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));

        SecurityContextHolder.setContext(createSecurityContext("owner"));

        // When
        shareService.revokeShare(1L);

        // Then
        verify(shareRepository).save(argThat(s -> s.getStatus() == CalendarShare.ShareStatus.REVOKED));
    }

    @Test
    void revokeShare_WithNonOwner_ShouldThrowException() {
        // Given
        CalendarShare share = new CalendarShare();
        share.setId(1L);
        share.setOwner(owner);
        share.setSharedWith(sharedUser);
        share.setStatus(CalendarShare.ShareStatus.ACCEPTED);

        when(shareRepository.findById(1L)).thenReturn(Optional.of(share));
        when(userRepository.findByUsername("shared")).thenReturn(Optional.of(sharedUser));

        SecurityContextHolder.setContext(createSecurityContext("shared"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            shareService.revokeShare(1L);
        });
        verify(shareRepository, never()).save(any());
    }

    @Test
    void revokeShare_WithInvalidId_ShouldThrowException() {
        // Given
        when(shareRepository.findById(999L)).thenReturn(Optional.empty());

        SecurityContextHolder.setContext(createSecurityContext("owner"));

        // When & Then
        assertThrows(EntityNotFoundException.class, () -> {
            shareService.revokeShare(999L);
        });
    }

    @Test
    void acceptInvite_WithEmailBasedInvite_ShouldLinkUserAndAccept() {
        // Given
        CalendarShare share = new CalendarShare();
        share.setId(1L);
        share.setOwner(owner);
        share.setSharedWith(null); // Email-based invite
        share.setSharedEmail("shared@example.com");
        share.setPermission(CalendarShare.SharePermission.VIEW_ONLY);
        share.setStatus(CalendarShare.ShareStatus.PENDING);
        share.setInviteToken("email-token");

        when(shareRepository.findByInviteToken("email-token")).thenReturn(Optional.of(share));
        when(shareRepository.save(any(CalendarShare.class))).thenReturn(share);
        when(userRepository.findByUsername("shared")).thenReturn(Optional.of(sharedUser));

        SecurityContextHolder.setContext(createSecurityContext("shared"));

        // When
        CalendarShareDto result = shareService.acceptInvite("email-token");

        // Then
        verify(shareRepository).save(argThat(s -> 
            s.getStatus() == CalendarShare.ShareStatus.ACCEPTED && 
            s.getSharedWith() == sharedUser &&
            s.getAcceptedAt() != null
        ));
        verify(notificationService).createCalendarShareAccepted(any(User.class), any(CalendarShare.class));
        assertThat(result).isNotNull();
    }

    @Test
    void acceptInvite_WithWrongUser_ShouldThrowException() {
        // Given
        CalendarShare share = new CalendarShare();
        share.setId(1L);
        share.setOwner(owner);
        share.setSharedWith(sharedUser);
        share.setSharedEmail("shared@example.com");
        share.setStatus(CalendarShare.ShareStatus.PENDING);
        share.setInviteToken("valid-token");

        User wrongUser = new User();
        wrongUser.setUsername("wrong");
        wrongUser.setEmail("wrong@example.com");

        when(shareRepository.findByInviteToken("valid-token")).thenReturn(Optional.of(share));
        when(userRepository.findByUsername("wrong")).thenReturn(Optional.of(wrongUser));

        SecurityContextHolder.setContext(createSecurityContext("wrong"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            shareService.acceptInvite("valid-token");
        });
    }

    @Test
    void acceptInvite_WithAlreadyAcceptedInvite_ShouldThrowException() {
        // Given
        CalendarShare share = new CalendarShare();
        share.setId(1L);
        share.setOwner(owner);
        share.setSharedWith(sharedUser);
        share.setStatus(CalendarShare.ShareStatus.ACCEPTED); // Already accepted
        share.setInviteToken("valid-token");

        when(shareRepository.findByInviteToken("valid-token")).thenReturn(Optional.of(share));
        when(userRepository.findByUsername("shared")).thenReturn(Optional.of(sharedUser));

        SecurityContextHolder.setContext(createSecurityContext("shared"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            shareService.acceptInvite("valid-token");
        });
    }

    @Test
    void shareCalendar_WithAlreadySharedCalendar_ShouldThrowException() {
        // Given
        ShareCalendarRequest request = new ShareCalendarRequest("shared@example.com", null, CalendarShare.SharePermission.VIEW_ONLY, "#FF0000");
        
        CalendarShare existingShare = new CalendarShare();
        existingShare.setOwner(owner);
        existingShare.setSharedWith(sharedUser);
        
        when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
        when(userRepository.findByEmail("shared@example.com")).thenReturn(Optional.of(sharedUser));
        when(shareRepository.findExistingShare(owner, sharedUser, "shared@example.com"))
                .thenReturn(Optional.of(existingShare));

        SecurityContextHolder.setContext(createSecurityContext("owner"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            shareService.shareCalendar(request);
        });
        verify(shareRepository, never()).save(any());
    }

    @Test
    void shareCalendar_WithUsernameOnly_ShouldCreateShare() {
        // Given
        ShareCalendarRequest request = new ShareCalendarRequest(null, "shared", CalendarShare.SharePermission.EDIT, null);
        
        when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
        when(userRepository.findByUsername("shared")).thenReturn(Optional.of(sharedUser));
        when(shareRepository.findExistingShare(owner, sharedUser, sharedUser.getEmail())).thenReturn(Optional.empty());
        
        CalendarShare savedShare = new CalendarShare();
        savedShare.setId(1L);
        savedShare.setOwner(owner);
        savedShare.setSharedWith(sharedUser);
        savedShare.setPermission(CalendarShare.SharePermission.EDIT);
        savedShare.setStatus(CalendarShare.ShareStatus.PENDING);
        
        when(shareRepository.save(any(CalendarShare.class))).thenReturn(savedShare);

        SecurityContextHolder.setContext(createSecurityContext("owner"));

        // When
        CalendarShareDto result = shareService.shareCalendar(request);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.sharedWithUsername()).isEqualTo("shared");
        assertThat(result.permission()).isEqualTo(CalendarShare.SharePermission.EDIT);
        verify(shareRepository).save(any(CalendarShare.class));
        verify(notificationService).createCalendarShareInvite(any(User.class), any(CalendarShare.class));
    }

    @Test
    void shareCalendar_WithoutColor_ShouldGenerateRandomColor() {
        // Given
        ShareCalendarRequest request = new ShareCalendarRequest("shared@example.com", null, CalendarShare.SharePermission.VIEW_ONLY, null);
        
        when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
        when(userRepository.findByEmail("shared@example.com")).thenReturn(Optional.of(sharedUser));
        when(shareRepository.findExistingShare(owner, sharedUser, "shared@example.com")).thenReturn(Optional.empty());
        
        CalendarShare savedShare = new CalendarShare();
        savedShare.setId(1L);
        savedShare.setOwner(owner);
        savedShare.setSharedWith(sharedUser);
        savedShare.setPermission(CalendarShare.SharePermission.VIEW_ONLY);
        savedShare.setStatus(CalendarShare.ShareStatus.PENDING);
        savedShare.setColor("#FF6B6B"); // Mocked random color
        
        when(shareRepository.save(any(CalendarShare.class))).thenReturn(savedShare);

        SecurityContextHolder.setContext(createSecurityContext("owner"));

        // When
        CalendarShareDto result = shareService.shareCalendar(request);

        // Then
        assertThat(result).isNotNull();
        verify(shareRepository).save(argThat(share -> 
            share.getColor() != null && 
            share.getColor().startsWith("#") &&
            share.getColor().length() == 7
        ));
    }

    private SecurityContext createSecurityContext(String username) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        Authentication auth = new UsernamePasswordAuthenticationToken(username, null);
        context.setAuthentication(auth);
        return context;
    }
} 