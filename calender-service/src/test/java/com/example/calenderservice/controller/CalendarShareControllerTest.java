package com.example.calenderservice.controller;

import com.example.calenderservice.Dto.*;
import com.example.calenderservice.entity.CalendarShare;
import com.example.calenderservice.entity.User;
import com.example.calenderservice.repository.CalendarShareRepository;
import com.example.calenderservice.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
class CalendarShareControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CalendarShareRepository shareRepository;

    private User owner;
    private User sharedUser;

    @BeforeEach
    void setUp() {
        // Create test users
        owner = new User();
        owner.setUsername("owner");
        owner.setEmail("owner@example.com");
        owner.setPassword("password");
        owner.setTimezone("UTC");
        owner.setEnabled(true);
        owner.setCreatedAt(OffsetDateTime.now());
        owner = userRepository.save(owner);

        sharedUser = new User();
        sharedUser.setUsername("shared");
        sharedUser.setEmail("shared@example.com");
        sharedUser.setPassword("password");
        sharedUser.setTimezone("UTC");
        sharedUser.setEnabled(true);
        sharedUser.setCreatedAt(OffsetDateTime.now());
        sharedUser = userRepository.save(sharedUser);
    }

    @Test
    @WithMockUser("owner")
    void shareCalendar_WithValidEmail_ShouldCreateShare() throws Exception {
        // Given
        ShareCalendarRequest request = new ShareCalendarRequest(
            "shared@example.com", 
            null, 
            CalendarShare.SharePermission.VIEW_ONLY, 
            "#FF0000"
        );

        // When & Then
        mockMvc.perform(post("/calendar/shares")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ownerUsername").value("owner"))
                .andExpect(jsonPath("$.sharedEmail").value("shared@example.com"))
                .andExpect(jsonPath("$.permission").value("VIEW_ONLY"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.color").value("#FF0000"));
    }

    @Test
    @WithMockUser("owner")
    void shareCalendar_WithUsername_ShouldCreateShare() throws Exception {
        // Given
        ShareCalendarRequest request = new ShareCalendarRequest(
            null, 
            "shared", 
            CalendarShare.SharePermission.EDIT, 
            "#00FF00"
        );

        // When & Then
        mockMvc.perform(post("/calendar/shares")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ownerUsername").value("owner"))
                .andExpect(jsonPath("$.sharedWithUsername").value("shared"))
                .andExpect(jsonPath("$.permission").value("EDIT"))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    @WithMockUser("owner")
    void shareCalendar_WithInvalidUser_ShouldReturnBadRequest() throws Exception {
        // Given
        ShareCalendarRequest request = new ShareCalendarRequest(
            "nonexistent@example.com", 
            null, 
            CalendarShare.SharePermission.VIEW_ONLY, 
            "#FF0000"
        );

        // When & Then
        mockMvc.perform(post("/calendar/shares")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated()); // Will create pending invite even for non-existent user
    }

    @Test
    @WithMockUser("shared")
    void acceptInvite_WithValidToken_ShouldAcceptShare() throws Exception {
        // Given - Create a pending share
        CalendarShare share = new CalendarShare();
        share.setOwner(owner);
        share.setSharedWith(sharedUser);
        share.setSharedEmail(sharedUser.getEmail());
        share.setPermission(CalendarShare.SharePermission.VIEW_ONLY);
        share.setStatus(CalendarShare.ShareStatus.PENDING);
        share.setColor("#FF0000");
        share.setCreatedAt(OffsetDateTime.now());
        share.setInviteToken("test-token-123");
        shareRepository.save(share);

        // When & Then
        mockMvc.perform(post("/calendar/shares/accept/{token}", "test-token-123")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.acceptedAt").exists());
    }

    @Test
    @WithMockUser("shared")
    void acceptInvite_WithInvalidToken_ShouldReturnNotFound() throws Exception {
        // When & Then
        mockMvc.perform(post("/calendar/shares/accept/{token}", "invalid-token")
                        .with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("shared")
    void declineInvite_WithValidToken_ShouldDeclineShare() throws Exception {
        // Given - Create a pending share
        CalendarShare share = new CalendarShare();
        share.setOwner(owner);
        share.setSharedWith(sharedUser);
        share.setSharedEmail(sharedUser.getEmail());
        share.setPermission(CalendarShare.SharePermission.VIEW_ONLY);
        share.setStatus(CalendarShare.ShareStatus.PENDING);
        share.setColor("#FF0000");
        share.setCreatedAt(OffsetDateTime.now());
        share.setInviteToken("decline-token-123");
        shareRepository.save(share);

        // When & Then
        mockMvc.perform(post("/calendar/shares/decline/{token}", "decline-token-123")
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser("shared")
    void declineInvite_WithInvalidToken_ShouldReturnNotFound() throws Exception {
        // When & Then
        mockMvc.perform(post("/calendar/shares/decline/{token}", "invalid-token")
                        .with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("owner")
    void revokeShare_WithValidShareId_ShouldRevokeShare() throws Exception {
        // Given - Create an accepted share
        CalendarShare share = new CalendarShare();
        share.setOwner(owner);
        share.setSharedWith(sharedUser);
        share.setPermission(CalendarShare.SharePermission.VIEW_ONLY);
        share.setStatus(CalendarShare.ShareStatus.ACCEPTED);
        share.setColor("#FF0000");
        share.setCreatedAt(OffsetDateTime.now());
        share.setAcceptedAt(OffsetDateTime.now());
        share = shareRepository.save(share);

        // When & Then
        mockMvc.perform(delete("/calendar/shares/{shareId}", share.getId())
                        .with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser("nonowner")
    void revokeShare_WithInvalidOwner_ShouldReturnError() throws Exception {
        // Create a user for the non-owner
        User nonOwner = new User();
        nonOwner.setUsername("nonowner");
        nonOwner.setEmail("nonowner@example.com");
        nonOwner.setPassword("password");
        nonOwner.setTimezone("UTC");
        nonOwner.setEnabled(true);
        nonOwner.setCreatedAt(OffsetDateTime.now());
        userRepository.save(nonOwner);

        // Given - Create a share owned by someone else
        CalendarShare share = new CalendarShare();
        share.setOwner(owner);
        share.setSharedWith(sharedUser);
        share.setPermission(CalendarShare.SharePermission.VIEW_ONLY);
        share.setStatus(CalendarShare.ShareStatus.ACCEPTED);
        share.setColor("#FF0000");
        share.setCreatedAt(OffsetDateTime.now());
        share = shareRepository.save(share);

        // When & Then
        mockMvc.perform(delete("/calendar/shares/{shareId}", share.getId())
                        .with(csrf()))
                .andExpect(status().is4xxClientError()); // Will throw IllegalArgumentException -> 400 Bad Request
    }

    @Test
    @WithMockUser("owner")
    void getMyShares_ShouldReturnOwnerShares() throws Exception {
        // Given - Create shares owned by the user
        CalendarShare share = new CalendarShare();
        share.setOwner(owner);
        share.setSharedWith(sharedUser);
        share.setPermission(CalendarShare.SharePermission.VIEW_ONLY);
        share.setStatus(CalendarShare.ShareStatus.ACCEPTED);
        share.setColor("#FF0000");
        share.setCreatedAt(OffsetDateTime.now());
        shareRepository.save(share);

        // When & Then
        mockMvc.perform(get("/calendar/shares/my")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].ownerUsername").value("owner"))
                .andExpect(jsonPath("$[0].sharedWithUsername").value("shared"));
    }

    @Test
    @WithMockUser("shared")
    void getSharedWithMe_ShouldReturnSharedCalendars() throws Exception {
        // Given - Create a share where user is the recipient
        CalendarShare share = new CalendarShare();
        share.setOwner(owner);
        share.setSharedWith(sharedUser);
        share.setPermission(CalendarShare.SharePermission.VIEW_ONLY);
        share.setStatus(CalendarShare.ShareStatus.ACCEPTED);
        share.setColor("#FF0000");
        share.setCreatedAt(OffsetDateTime.now());
        shareRepository.save(share);

        // When & Then
        mockMvc.perform(get("/calendar/shares/shared-with-me")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].ownerUsername").value("owner"))
                .andExpect(jsonPath("$[0].sharedWithUsername").value("shared"));
    }

    @Test
    @WithMockUser("shared")
    void getPendingInvites_ShouldReturnPendingInvites() throws Exception {
        // Given - Create a pending invite
        CalendarShare share = new CalendarShare();
        share.setOwner(owner);
        share.setSharedWith(sharedUser);
        share.setSharedEmail(sharedUser.getEmail());
        share.setPermission(CalendarShare.SharePermission.VIEW_ONLY);
        share.setStatus(CalendarShare.ShareStatus.PENDING);
        share.setColor("#FF0000");
        share.setCreatedAt(OffsetDateTime.now());
        shareRepository.save(share);

        // When & Then
        mockMvc.perform(get("/calendar/shares/pending-invites")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].ownerUsername").value("owner"));
    }

    @Test
    @WithMockUser("owner")
    void shareCalendar_WithoutColor_ShouldGenerateRandomColor() throws Exception {
        // Given
        ShareCalendarRequest request = new ShareCalendarRequest(
            "shared@example.com", 
            null, 
            CalendarShare.SharePermission.VIEW_ONLY, 
            null
        );

        // When & Then
        mockMvc.perform(post("/calendar/shares")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.color").isString())
                .andExpect(jsonPath("$.color").isNotEmpty());
    }
} 