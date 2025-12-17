package com.example.calenderservice.service;

import com.example.calenderservice.Dto.*;
import com.example.calenderservice.entity.*;
import com.example.calenderservice.repository.*;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional
public class CalendarShareService {

    private final CalendarShareRepository shareRepo;
    private final UserRepository userRepo;
    private final NotificationRepository notificationRepo;
    private final NotificationService notificationService;

    private User getCurrentUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepo.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
    }

    public CalendarShareDto shareCalendar(ShareCalendarRequest request) {
        User owner = getCurrentUser();
        
        // Find target user by email or username
        User targetUser = null;
        if (request.username() != null && !request.username().trim().isEmpty()) {
            targetUser = userRepo.findByUsername(request.username()).orElse(null);
        }
        if (targetUser == null && request.email() != null) {
            targetUser = userRepo.findByEmail(request.email()).orElse(null);
        }

        // Check if share already exists
        String emailToCheck = request.email() != null ? request.email() : 
                             (targetUser != null ? targetUser.getEmail() : null);
        Optional<CalendarShare> existingShare = shareRepo.findExistingShare(owner, targetUser, emailToCheck);
        
        if (existingShare.isPresent()) {
            throw new IllegalArgumentException("Calendar is already shared with this user");
        }

        // Create calendar share
        CalendarShare share = new CalendarShare();
        share.setOwner(owner);
        share.setSharedWith(targetUser); // null if user doesn't exist yet
        share.setSharedEmail(emailToCheck);
        share.setPermission(request.permission());
        share.setColor(request.color() != null ? request.color() : generateRandomColor());
        share.setStatus(CalendarShare.ShareStatus.PENDING);
        
        CalendarShare savedShare = shareRepo.save(share);

        // Create notification for target user (if they exist)
        if (targetUser != null) {
            notificationService.createCalendarShareInvite(targetUser, savedShare);
        }

        return mapToDto(savedShare);
    }

    public CalendarShareDto acceptInvite(String inviteToken) {
        CalendarShare share = shareRepo.findByInviteToken(inviteToken)
                .orElseThrow(() -> new EntityNotFoundException("Invalid invite token"));

        User currentUser = getCurrentUser();
        
        // If share was sent by email and user didn't exist, link it now
        if (share.getSharedWith() == null && 
            share.getSharedEmail() != null && 
            share.getSharedEmail().equals(currentUser.getEmail())) {
            share.setSharedWith(currentUser);
        }

        // Verify user can accept this invite
        if (!currentUser.equals(share.getSharedWith()) && 
            !currentUser.getEmail().equals(share.getSharedEmail())) {
            throw new IllegalArgumentException("You cannot accept this invite");
        }

        if (share.getStatus() != CalendarShare.ShareStatus.PENDING) {
            throw new IllegalArgumentException("Invite has already been responded to");
        }

        share.setStatus(CalendarShare.ShareStatus.ACCEPTED);
        share.setAcceptedAt(OffsetDateTime.now());
        share.setSharedWith(currentUser); // Ensure it's set
        
        CalendarShare savedShare = shareRepo.save(share);

        // Notify owner that invite was accepted
        notificationService.createCalendarShareAccepted(share.getOwner(), savedShare);

        return mapToDto(savedShare);
    }

    public void declineInvite(String inviteToken) {
        CalendarShare share = shareRepo.findByInviteToken(inviteToken)
                .orElseThrow(() -> new EntityNotFoundException("Invalid invite token"));

        User currentUser = getCurrentUser();
        
        if (!currentUser.equals(share.getSharedWith()) && 
            !currentUser.getEmail().equals(share.getSharedEmail())) {
            throw new IllegalArgumentException("You cannot decline this invite");
        }

        share.setStatus(CalendarShare.ShareStatus.DECLINED);
        shareRepo.save(share);

        // Notify owner that invite was declined
        notificationService.createCalendarShareDeclined(share.getOwner(), share);
    }

    public void revokeShare(Long shareId) {
        CalendarShare share = shareRepo.findById(shareId)
                .orElseThrow(() -> new EntityNotFoundException("Share not found"));

        User currentUser = getCurrentUser();
        if (!currentUser.equals(share.getOwner())) {
            throw new IllegalArgumentException("Only the calendar owner can revoke shares");
        }

        share.setStatus(CalendarShare.ShareStatus.REVOKED);
        shareRepo.save(share);
    }

    public List<CalendarShareDto> getMyShares() {
        User currentUser = getCurrentUser();
        List<CalendarShare> shares = shareRepo.findByOwner(currentUser);
        return shares.stream().map(this::mapToDto).toList();
    }

    public List<CalendarShareDto> getSharedWithMe() {
        User currentUser = getCurrentUser();
        List<CalendarShare> shares = shareRepo.findAcceptedSharesForUser(currentUser);
        return shares.stream().map(this::mapToDto).toList();
    }

    public List<CalendarShareDto> getPendingInvites() {
        User currentUser = getCurrentUser();
        List<CalendarShare> pending = shareRepo.findPendingInvitesForUser(currentUser, currentUser.getEmail());
        return pending.stream().map(this::mapToDto).toList();
    }

    public boolean hasViewAccess(User eventOwner, User requestingUser) {
        if (eventOwner.equals(requestingUser)) {
            return true; // Own calendar
        }
        
        Optional<CalendarShare> share = shareRepo.findAcceptedShareBetweenUsers(eventOwner, requestingUser);
        return share.isPresent();
    }

    public boolean hasEditAccess(User eventOwner, User requestingUser) {
        if (eventOwner.equals(requestingUser)) {
            return true; // Own calendar
        }
        
        Optional<CalendarShare> share = shareRepo.findAcceptedShareBetweenUsers(eventOwner, requestingUser);
        return share.isPresent() && 
               share.get().getPermission() == CalendarShare.SharePermission.EDIT;
    }

    private CalendarShareDto mapToDto(CalendarShare share) {
        return CalendarShareDto.builder()
                .id(share.getId())
                .ownerUsername(share.getOwner().getUsername())
                .ownerEmail(share.getOwner().getEmail())
                .sharedWithUsername(share.getSharedWith() != null ? share.getSharedWith().getUsername() : null)
                .sharedWithEmail(share.getSharedWith() != null ? share.getSharedWith().getEmail() : null)
                .sharedEmail(share.getSharedEmail())
                .permission(share.getPermission())
                .status(share.getStatus())
                .color(share.getColor())
                .createdAt(share.getCreatedAt())
                .acceptedAt(share.getAcceptedAt())
                .inviteToken(share.getInviteToken())
                .build();
    }

    private String generateRandomColor() {
        String[] colors = {"#FF6B6B", "#4ECDC4", "#45B7D1", "#96CEB4", "#FFEAA7", "#DDA0DD", "#98D8C8", "#F7DC6F"};
        return colors[(int) (Math.random() * colors.length)];
    }
} 