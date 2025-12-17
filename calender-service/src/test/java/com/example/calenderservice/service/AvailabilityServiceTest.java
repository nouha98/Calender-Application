package com.example.calenderservice.service;

import com.example.calenderservice.Dto.AvailabilityDto;
import com.example.calenderservice.Dto.AvailabilityRequest;
import com.example.calenderservice.Dto.SchedulingSuggestion;
import com.example.calenderservice.entity.Event;
import com.example.calenderservice.entity.User;
import com.example.calenderservice.entity.RecurrenceRule;
import com.example.calenderservice.repository.CalendarShareRepository;
import com.example.calenderservice.repository.EventRepository;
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

import java.time.ZonedDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AvailabilityServiceTest {

    @Mock
    private EventRepository eventRepo;

    @Mock
    private UserRepository userRepo;

    @Mock
    private CalendarShareRepository shareRepo;

    @Mock
    private SecurityContext securityContext;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private AvailabilityService availabilityService;

    private User currentUser;
    private User targetUser;
    private ZonedDateTime startTime;
    private ZonedDateTime endTime;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.setContext(securityContext);
        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.getName()).thenReturn("currentuser");

        currentUser = new User();
        currentUser.setId(1L);
        currentUser.setUsername("currentuser");
        currentUser.setTimezone("America/New_York");

        targetUser = new User();
        targetUser.setId(2L);
        targetUser.setUsername("targetuser");
        targetUser.setTimezone("Europe/Berlin");

        when(userRepo.findByUsername("currentuser")).thenReturn(Optional.of(currentUser));

        startTime = ZonedDateTime.now().withHour(9).withMinute(0).withSecond(0).withNano(0);
        endTime = startTime.plusDays(1);
    }

    @Test
    void getAvailability_WithValidUsernames_ShouldReturnAvailability() {
        // Given
        AvailabilityRequest request = AvailabilityRequest.builder()
                .startTime(startTime)
                .endTime(endTime)
                .usernames(Arrays.asList("targetuser"))
                .durationMinutes(60)
                .build();

        Event busyEvent = createEvent("Meeting", startTime.plusHours(2), startTime.plusHours(3));
        
        when(userRepo.findByUsername("targetuser")).thenReturn(Optional.of(targetUser));
        when(shareRepo.findAcceptedShareBetweenUsers(targetUser, currentUser))
                .thenReturn(Optional.of(createDummyShare()));
        when(eventRepo.findForUserOrCollaboratorOrSharedCalendars(
                eq("targetuser"), any(ZonedDateTime.class), any(ZonedDateTime.class)))
                .thenReturn(Arrays.asList(busyEvent));

        // When
        List<AvailabilityDto> result = availabilityService.getAvailability(request);

        // Then
        assertEquals(1, result.size());
        
        AvailabilityDto availability = result.get(0);
        assertEquals("targetuser", availability.username());
        assertEquals("Europe/Berlin", availability.timezone());
        assertEquals(1, availability.busySlots().size());
        assertTrue(availability.availableSlots().size() > 0);

        AvailabilityDto.TimeSlot busySlot = availability.busySlots().get(0);
        assertEquals("Meeting", busySlot.eventTitle());
    }

    @Test
    void getAvailability_WithNonExistentUser_ShouldThrowException() {
        // Given
        AvailabilityRequest request = AvailabilityRequest.builder()
                .startTime(startTime)
                .endTime(endTime)
                .usernames(Arrays.asList("nonexistent"))
                .build();

        when(userRepo.findByUsername("nonexistent")).thenReturn(Optional.empty());

        // When & Then
        assertThrows(jakarta.persistence.EntityNotFoundException.class, () -> {
            availabilityService.getAvailability(request);
        });
    }

    @Test
    void getAvailability_WithoutCalendarAccess_ShouldThrowException() {
        // Given
        AvailabilityRequest request = AvailabilityRequest.builder()
                .startTime(startTime)
                .endTime(endTime)
                .usernames(Arrays.asList("targetuser"))
                .build();

        when(userRepo.findByUsername("targetuser")).thenReturn(Optional.of(targetUser));
        when(shareRepo.findAcceptedShareBetweenUsers(targetUser, currentUser))
                .thenReturn(Optional.empty());

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            availabilityService.getAvailability(request);
        });
    }

    @Test
    void getSchedulingSuggestions_WithCommonAvailability_ShouldReturnSuggestions() {
        // Given
        User user2 = new User();
        user2.setUsername("user2");
        user2.setTimezone("UTC");

        AvailabilityRequest request = AvailabilityRequest.builder()
                .startTime(startTime)
                .endTime(endTime)
                .usernames(Arrays.asList("targetuser", "user2"))
                .durationMinutes(60)
                .build();

        when(userRepo.findByUsername("targetuser")).thenReturn(Optional.of(targetUser));
        when(userRepo.findByUsername("user2")).thenReturn(Optional.of(user2));
        when(shareRepo.findAcceptedShareBetweenUsers(any(User.class), eq(currentUser)))
                .thenReturn(Optional.of(createDummyShare()));
        when(eventRepo.findForUserOrCollaboratorOrSharedCalendars(
                anyString(), any(ZonedDateTime.class), any(ZonedDateTime.class)))
                .thenReturn(Arrays.asList()); // No busy events = fully available

        // When
        List<SchedulingSuggestion> result = availabilityService.getSchedulingSuggestions(request);

        // Then
        assertFalse(result.isEmpty());
        
        SchedulingSuggestion suggestion = result.get(0);
        assertNotNull(suggestion.suggestedStart());
        assertNotNull(suggestion.suggestedEnd());
        assertEquals(2, suggestion.participants().size());
        
        // Verify timezone information is included
        suggestion.participants().forEach(participant -> {
            assertNotNull(participant.timezone());
            assertNotNull(participant.localTime());
            assertTrue(participant.isAvailable());
        });
    }

    @Test
    void getSchedulingSuggestions_WithoutDuration_ShouldThrowException() {
        // Given
        AvailabilityRequest request = AvailabilityRequest.builder()
                .startTime(startTime)
                .endTime(endTime)
                .usernames(Arrays.asList("targetuser"))
                .build(); // No duration

        when(userRepo.findByUsername("targetuser")).thenReturn(Optional.of(targetUser));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            availabilityService.getSchedulingSuggestions(request);
        });
    }

    @Test
    void getSchedulingSuggestions_WithNoCommonAvailability_ShouldReturnEmptyList() {
        // Given
        AvailabilityRequest request = AvailabilityRequest.builder()
                .startTime(startTime)
                .endTime(endTime)
                .usernames(Arrays.asList("targetuser"))
                .durationMinutes(60)
                .build();

        // Create events that completely fill the time range
        Event allDayEvent = createEvent("All Day", startTime, endTime);
        
        when(userRepo.findByUsername("targetuser")).thenReturn(Optional.of(targetUser));
        when(shareRepo.findAcceptedShareBetweenUsers(targetUser, currentUser))
                .thenReturn(Optional.of(createDummyShare()));
        when(eventRepo.findForUserOrCollaboratorOrSharedCalendars(
                eq("targetuser"), any(ZonedDateTime.class), any(ZonedDateTime.class)))
                .thenReturn(Arrays.asList(allDayEvent));

        // When
        List<SchedulingSuggestion> result = availabilityService.getSchedulingSuggestions(request);

        // Then
        assertTrue(result.isEmpty());
    }

    @Test
    void calculateUserAvailability_WithDifferentTimezone_ShouldHandleTimezoneConversion() {
        // Given
        targetUser.setTimezone("Asia/Tokyo");
        
        AvailabilityRequest request = AvailabilityRequest.builder()
                .startTime(startTime)
                .endTime(endTime)
                .usernames(Arrays.asList("targetuser"))
                .build();

        when(userRepo.findByUsername("targetuser")).thenReturn(Optional.of(targetUser));
        when(shareRepo.findAcceptedShareBetweenUsers(targetUser, currentUser))
                .thenReturn(Optional.of(createDummyShare()));
        when(eventRepo.findForUserOrCollaboratorOrSharedCalendars(
                anyString(), any(ZonedDateTime.class), any(ZonedDateTime.class)))
                .thenReturn(Arrays.asList());

        // When
        List<AvailabilityDto> result = availabilityService.getAvailability(request);

        // Then
        assertEquals(1, result.size());
        assertEquals("Asia/Tokyo", result.get(0).timezone());
        
        // Verify that timezone conversion was applied (repository should be called with converted times)
        verify(eventRepo).findForUserOrCollaboratorOrSharedCalendars(
                eq("targetuser"), 
                argThat(time -> time.getZone().getId().equals("Asia/Tokyo")),
                argThat(time -> time.getZone().getId().equals("Asia/Tokyo"))
        );
    }

    private Event createEvent(String title, ZonedDateTime start, ZonedDateTime end) {
        Event event = new Event();
        event.setId(1L);
        event.setTitle(title);
        event.setStartTime(start);
        event.setEndTime(end);
        event.setRecurrence(RecurrenceRule.NONE);
        event.setCreatedBy("targetuser");
        return event;
    }

    private com.example.calenderservice.entity.CalendarShare createDummyShare() {
        com.example.calenderservice.entity.CalendarShare share = 
            new com.example.calenderservice.entity.CalendarShare();
        share.setOwner(targetUser);
        share.setSharedWith(currentUser);
        share.setPermission(com.example.calenderservice.entity.CalendarShare.SharePermission.VIEW_ONLY);
        share.setStatus(com.example.calenderservice.entity.CalendarShare.ShareStatus.ACCEPTED);
        return share;
    }
} 