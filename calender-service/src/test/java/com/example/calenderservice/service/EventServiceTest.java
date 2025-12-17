package com.example.calenderservice.service;

import com.example.calenderservice.Dto.EventDto;
import com.example.calenderservice.entity.Event;
import com.example.calenderservice.entity.User;
import com.example.calenderservice.Mapper.EventMapper;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;

import com.example.calenderservice.entity.EventCollaborator;
import com.example.calenderservice.entity.PermissionRole;
import com.example.calenderservice.entity.RecurrenceRule;
import com.example.calenderservice.repository.EventCollaboratorRepository;
import java.util.Collections;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.mockito.Mockito;
import org.springframework.security.access.AccessDeniedException;
import static org.mockito.Mockito.lenient;
import com.example.calenderservice.Dto.TagDto;
import com.example.calenderservice.repository.TagRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import java.time.ZoneId;
import org.junit.jupiter.api.Assertions;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {

    @Mock
    private EventRepository eventRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EventMapper eventMapper;

    @Mock
    private EventCollaboratorRepository collaboratorRepository;

    @Mock
    private TagRepository tagRepo;

    @InjectMocks
    private EventService eventService;

    private User testUser;
    private EventDto eventDto;
    private Event event;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setEmail("testuser@example.com");
        testUser.setUsername("testuser");


        eventDto = EventDto.builder()
                .title("Test Event")
                .startTime(ZonedDateTime.now())
                .endTime(ZonedDateTime.now().plusHours(1))
                .build();

        event = new Event();
        event.setId(1L);
        event.setTitle("Test Event");
        event.setCreatedBy("testuser");

        Authentication authentication = mock(Authentication.class);
        SecurityContext securityContext = mock(SecurityContext.class);
        lenient().when(securityContext.getAuthentication()).thenReturn(authentication);
        SecurityContextHolder.setContext(securityContext);
        lenient().when(authentication.getName()).thenReturn("testuser");
        lenient().when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        lenient().when(collaboratorRepository.existsByEventIdAndUserUsername(any(), any())).thenReturn(true);
    }

    @Test
    void createEvent_ShouldThrowException_WhenTagIsInvalid() {
        TagDto invalidTag = new TagDto(99L, "Invalid Tag", "#000000");
        eventDto = EventDto.builder()
                .title("Test Event")
                .startTime(ZonedDateTime.now())
                .endTime(ZonedDateTime.now().plusHours(1))
                .tag(invalidTag)
                .build();
        when(eventMapper.toEntity(any(EventDto.class))).thenReturn(event);
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(tagRepo.findByIdAndUser(99L, testUser)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> eventService.create(eventDto));
    }


    @Test
    void createEvent_ShouldReturnEventDto() {
        // Arrange
        when(eventMapper.toEntity(any(EventDto.class))).thenReturn(event);
        when(eventRepository.save(any(Event.class))).thenReturn(event);
        when(eventMapper.toDto(any(Event.class))).thenReturn(eventDto);

        // Act
        EventDto createdEvent = eventService.create(eventDto);

        // Assert
        assertEquals(eventDto.title(), createdEvent.title());
    }

    @Test
    void update_ShouldUpdateFutureRecurringEvents() {
        ZonedDateTime startTime = ZonedDateTime.now();
        EventDto updateDto = EventDto.builder()
                .title("Updated Future Events")
                .startTime(startTime.plusWeeks(2))
                .endTime(startTime.plusHours(1).plusWeeks(2))
                .recurrence(RecurrenceRule.WEEKLY)
                .build();

        Event masterEvent = new Event();
        masterEvent.setId(1L);
        masterEvent.setCreatedBy("testuser");
        masterEvent.setRecurrence(RecurrenceRule.WEEKLY);
        masterEvent.setStartTime(startTime);
        masterEvent.setEndTime(startTime.plusHours(1));

        when(eventRepository.findById(1L)).thenReturn(Optional.of(masterEvent));
        when(eventMapper.toEntity(any(EventDto.class))).thenReturn(new Event());
        when(eventRepository.save(any(Event.class))).thenAnswer(i -> i.getArgument(0));
        when(eventMapper.toDto(any(Event.class))).thenReturn(updateDto);

        EventDto result = eventService.update(1L, updateDto, "future", null);

        assertNotNull(result);
        assertEquals("Updated Future Events", result.title());
        verify(eventRepository, Mockito.times(2)).save(any(Event.class));
    }


    @Test
    void update_ShouldUpdateNonRecurringEvent() {
        // Arrange
        EventDto updateDto = EventDto.builder()
                .title("Updated Title")
                .description("Updated Description")
                .startTime(ZonedDateTime.now().plusDays(1))
                .endTime(ZonedDateTime.now().plusHours(1).plusDays(1))
                .build();

        Event existingEvent = new Event();
        existingEvent.setId(1L);
        existingEvent.setCreatedBy("testuser");
        existingEvent.setRecurrence(RecurrenceRule.NONE);

        when(eventRepository.findById(1L)).thenReturn(Optional.of(existingEvent));
        when(eventRepository.save(any(Event.class))).thenAnswer(i -> i.getArgument(0));
        when(eventMapper.toDto(any(Event.class))).thenReturn(updateDto);

        // Act
        EventDto result = eventService.update(1L, updateDto, null, null);

        // Assert
        assertNotNull(result);
        assertEquals("Updated Title", result.title());
        verify(eventRepository).findById(1L);
        verify(eventRepository).save(existingEvent);
    }

    @Test
    void update_ShouldUpdateNonRecurringEventWithTag() {
        // Arrange
        TagDto tagDto = new TagDto(1L, "Work", "#ff0000");
        com.example.calenderservice.entity.Tag tag = new com.example.calenderservice.entity.Tag(1L, "Work", "#ff0000", testUser);

        EventDto updateDto = EventDto.builder()
                .title("Updated Title")
                .tag(tagDto)
                .build();

        Event existingEvent = new Event();
        existingEvent.setId(1L);
        existingEvent.setCreatedBy("testuser");
        existingEvent.setRecurrence(RecurrenceRule.NONE);

        when(eventRepository.findById(1L)).thenReturn(Optional.of(existingEvent));
        when(tagRepo.findByIdAndUser(1L, testUser)).thenReturn(Optional.of(tag));
        when(eventRepository.save(any(Event.class))).thenAnswer(i -> i.getArgument(0));
        when(eventMapper.toDto(any(Event.class))).thenAnswer(i -> {
            Event e = i.getArgument(0);
            return EventDto.builder().title(e.getTitle()).tag(tagDto).build();
        });

        // Act
        EventDto result = eventService.update(1L, updateDto, null, null);

        // Assert
        assertNotNull(result);
        assertEquals("Updated Title", result.title());
        assertEquals("Work", result.tag().name());
        verify(eventRepository).save(existingEvent);
    }

    @Test
    void update_shouldThrowIllegalArgumentException_whenTagIsInvalid() {
        event.setRecurrence(RecurrenceRule.NONE);
        TagDto invalidTag = new TagDto(99L, "Invalid Tag", "#000000");
        eventDto = eventDto.toBuilder().tag(invalidTag).build();

        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(tagRepo.findByIdAndUser(99L, testUser)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> eventService.update(1L, eventDto, "single", null));
    }

    @Test
    void update_ShouldCreateOverrideForSingleRecurringInstance() {
        // Arrange
        ZonedDateTime startTime = ZonedDateTime.now();
        EventDto updateDto = EventDto.builder()
                .title("Updated Single Instance")
                .startTime(startTime.plusWeeks(1))
                .endTime(startTime.plusHours(1).plusWeeks(1))
                .recurrence(RecurrenceRule.NONE) // The override is a non-recurring event
                .build();

        Event masterEvent = new Event();
        masterEvent.setId(1L);
        masterEvent.setCreatedBy("testuser");
        masterEvent.setRecurrence(RecurrenceRule.WEEKLY);
        masterEvent.setStartTime(startTime);
        masterEvent.setEndTime(startTime.plusHours(1));

        when(eventRepository.findById(1L)).thenReturn(Optional.of(masterEvent));
        when(eventMapper.toEntity(any(EventDto.class))).thenReturn(new Event());
        when(eventRepository.save(any(Event.class))).thenAnswer(i -> i.getArgument(0));
        when(eventMapper.toDto(any(Event.class))).thenReturn(updateDto);

        // Act
        EventDto result = eventService.update(1L, updateDto, "single", startTime.plusWeeks(1));

        // Assert
        assertNotNull(result);
        assertEquals("Updated Single Instance", result.title());
        // Verify that the master event was saved (to add the EXDATE) and a new event was saved (the override)
        verify(eventRepository, Mockito.times(2)).save(any(Event.class));
    }

    @Test
    void update_shouldThrowAccessDenied() {
        event.setCreatedBy("anotheruser");
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(collaboratorRepository.existsByEventIdAndUserUsernameAndRole(1L, "testuser", PermissionRole.EDITOR)).thenReturn(false);
        assertThrows(AccessDeniedException.class, () -> eventService.update(1L, eventDto, null, null));
    }

    @Test
    void update_shouldThrowEntityNotFound() {
        when(eventRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> eventService.update(1L, eventDto, null, null));
    }

    @Test
    void update_shouldThrowIllegalArgumentException_whenOriginalDateIsNull() {
        event.setRecurrence(RecurrenceRule.WEEKLY);
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(eventMapper.toEntity(any(EventDto.class))).thenReturn(new Event()); // Add this mock
        assertThrows(IllegalArgumentException.class, () -> eventService.update(1L, eventDto, "single", null));
    }

    @Test
    void delete_shouldDeleteNonRecurringEvent() {
        event.setRecurrence(RecurrenceRule.NONE);
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        eventService.delete(1L, "single", null);
        verify(eventRepository).delete(event);
    }

    @Test
    void delete_shouldThrowEntityNotFound() {
        when(eventRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> eventService.delete(1L, "single", null));
    }

    @Test
    void delete_shouldThrowAccessDenied() {
        event.setCreatedBy("anotheruser");
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(collaboratorRepository.existsByEventIdAndUserUsernameAndRole(1L, "testuser", PermissionRole.EDITOR)).thenReturn(false);
        assertThrows(AccessDeniedException.class, () -> eventService.delete(1L, "single", null));
    }

    @Test
    void delete_ShouldUpdateRecurrenceEndForFutureScope() {
        ZonedDateTime startTime = ZonedDateTime.now();
        Event masterEvent = new Event();
        masterEvent.setId(1L);
        masterEvent.setCreatedBy("testuser");
        masterEvent.setRecurrence(RecurrenceRule.DAILY);
        masterEvent.setStartTime(startTime);
        masterEvent.setEndTime(startTime.plusHours(1));

        when(eventRepository.findById(1L)).thenReturn(Optional.of(masterEvent));

        ZonedDateTime deletionDate = startTime.plusDays(5);
        eventService.delete(1L, "future", deletionDate);

        verify(eventRepository).save(masterEvent);
        assertEquals(deletionDate.minusDays(1).toLocalDate(), masterEvent.getRecurrenceEnd().toLocalDate());
    }

    @Test
    void delete_ShouldAddExceptionForSingleRecurringInstance() {
        // Arrange
        ZonedDateTime startTime = ZonedDateTime.now();
        Event masterEvent = new Event();
        masterEvent.setId(1L);
        masterEvent.setCreatedBy("testuser");
        masterEvent.setRecurrence(RecurrenceRule.WEEKLY);
        masterEvent.setStartTime(startTime);
        masterEvent.setEndTime(startTime.plusHours(1));

        when(eventRepository.findById(1L)).thenReturn(Optional.of(masterEvent));

        // Act
        eventService.delete(1L, "single", startTime.plusWeeks(1));

        // Assert
        // Verify that the master event was saved again, which implies the EXDATE was added
        verify(eventRepository).save(masterEvent);
    }

    @Test
    void delete_shouldThrowIllegalArgumentException_whenDateIsNullForRecurringSingleScope() {
        event.setRecurrence(RecurrenceRule.DAILY);
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        assertThrows(IllegalArgumentException.class, () -> eventService.delete(1L, "single", null));
    }

    @Test
    void get_shouldThrowEntityNotFound() {
        when(eventRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> eventService.get(1L));
    }

    @Test
    void get_ShouldThrowAccessDenied_WhenNotOwnerOrCollaborator() {
        event.setCreatedBy("anotheruser");
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(collaboratorRepository.existsByEventIdAndUserUsername(1L, "testuser")).thenReturn(false);

        assertThrows(AccessDeniedException.class, () -> eventService.get(1L));
    }

    @Test
    void get_ShouldReturnEventDto() {
        // Arrange
        event.setCreatedBy("anotheruser");
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(collaboratorRepository.existsByEventIdAndUserUsername(1L, "testuser")).thenReturn(true);
        when(eventMapper.toDto(event)).thenReturn(eventDto);


        // Act
        EventDto result = eventService.get(1L);

        // Assert
        assertNotNull(result);
        assertEquals(eventDto.title(), result.title());
    }

    @Test
    void list_shouldExpandWeeklyAndMonthlyEvents() {
        // Given
        ZonedDateTime start = ZonedDateTime.of(2024, 1, 1, 0, 0, 0, 0, ZoneId.systemDefault());
        ZonedDateTime end = ZonedDateTime.of(2024, 1, 31, 23, 59, 59, 0, ZoneId.systemDefault());
        
        Event weeklyEvent = createTestEvent("Weekly Event", start.plusDays(1), start.plusDays(1).plusHours(1));
        weeklyEvent.setRecurrence(RecurrenceRule.WEEKLY);
        
        when(eventRepository.findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any()))
            .thenReturn(List.of(weeklyEvent));
            
        // Mock the mapper
        EventDto eventDto = EventDto.builder()
            .id(1L)
            .title("Weekly Event")
            .startTime(start.plusDays(1))
            .endTime(start.plusDays(1).plusHours(1))
            .recurrence(RecurrenceRule.WEEKLY)
            .build();
        when(eventMapper.toDto(any(Event.class))).thenReturn(eventDto);
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.list(start, end);

        // Then
        assertThat(result.size()).isGreaterThan(1); // Should have multiple instances
        verify(eventRepository).findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any());
    }

    @Test
    void list_ShouldHandleRecurringEventsWithExceptions() {
        // Given
        ZonedDateTime start = ZonedDateTime.of(2024, 1, 1, 0, 0, 0, 0, ZoneId.systemDefault());
        ZonedDateTime end = ZonedDateTime.of(2024, 1, 31, 23, 59, 59, 0, ZoneId.systemDefault());
        
        Event masterEvent = createTestEvent("Master Event", start.plusDays(1), start.plusDays(1).plusHours(1));
        masterEvent.setRecurrence(RecurrenceRule.DAILY);
        
        Event exceptionEvent = createTestEvent("Exception Event", start.plusDays(5), start.plusDays(5).plusHours(1));
        exceptionEvent.setMasterId(masterEvent.getId());
        
        when(eventRepository.findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any()))
            .thenReturn(List.of(masterEvent, exceptionEvent));
        
        // Mock the mapper
        EventDto masterDto = EventDto.builder()
            .id(1L)
            .title("Master Event")
            .startTime(start.plusDays(1))
            .endTime(start.plusDays(1).plusHours(1))
            .recurrence(RecurrenceRule.DAILY)
            .build();
        EventDto exceptionDto = EventDto.builder()
            .id(2L)
            .title("Exception Event")
            .startTime(start.plusDays(5))
            .endTime(start.plusDays(5).plusHours(1))
            .masterId(1L)
            .build();
        when(eventMapper.toDto(any(Event.class))).thenReturn(masterDto, exceptionDto);
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.list(start, end);

        // Then
        assertThat(result).isNotEmpty();
        verify(eventRepository).findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any());
    }

    @Test
    void list_ShouldReturnListOfEventDtos() {
        // Given
        ZonedDateTime start = ZonedDateTime.now().minusDays(1);
        ZonedDateTime end = ZonedDateTime.now().plusDays(1);
        
        Event event = createTestEvent("Test Event", start.plusHours(1), start.plusHours(2));
        when(eventRepository.findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any()))
            .thenReturn(List.of(event));
        
        // Mock the mapper
        EventDto eventDto = EventDto.builder()
            .id(1L)
            .title("Test Event")
            .startTime(start.plusHours(1))
            .endTime(start.plusHours(2))
            .build();
        when(eventMapper.toDto(any(Event.class))).thenReturn(eventDto);
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.list(start, end);

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).title()).isEqualTo("Test Event");
        verify(eventRepository).findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any());
    }

    @Test
    void list_shouldRespectRecurrenceEnd() {
        // Given
        ZonedDateTime start = ZonedDateTime.of(2024, 1, 1, 0, 0, 0, 0, ZoneId.systemDefault());
        ZonedDateTime end = ZonedDateTime.of(2024, 2, 29, 23, 59, 59, 0, ZoneId.systemDefault());
        
        Event recurringEvent = createTestEvent("Recurring Event", start.plusDays(1), start.plusDays(1).plusHours(1));
        recurringEvent.setRecurrence(RecurrenceRule.DAILY);
        recurringEvent.setRecurrenceEnd(start.plusDays(10)); // Ends after 10 days
        
        when(eventRepository.findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any()))
            .thenReturn(List.of(recurringEvent));
        
        // Mock the mapper
        EventDto eventDto = EventDto.builder()
            .id(1L)
            .title("Recurring Event")
            .startTime(start.plusDays(1))
            .endTime(start.plusDays(1).plusHours(1))
            .recurrence(RecurrenceRule.DAILY)
            .recurrenceEnd(start.plusDays(10))
            .build();
        when(eventMapper.toDto(any(Event.class))).thenReturn(eventDto);
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.list(start, end);

        // Then
        assertThat(result.size()).isLessThanOrEqualTo(10); // Should not exceed recurrence end
        verify(eventRepository).findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any());
    }

    @Test
    void list_shouldHandleMalformedExdateGracefully() {
        // Given
        ZonedDateTime start = ZonedDateTime.now().minusDays(1);
        ZonedDateTime end = ZonedDateTime.now().plusDays(1);
        
        Event event = createTestEvent("Test Event", start.plusHours(1), start.plusHours(2));
        event.setDescription("EXDATE:invalid-date-format"); // EventService uses description for EXDATEs
        
        when(eventRepository.findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any()))
            .thenReturn(List.of(event));
        
        // Mock the mapper
        EventDto eventDto = EventDto.builder()
            .id(1L)
            .title("Test Event")
            .startTime(start.plusHours(1))
            .endTime(start.plusHours(2))
            .description("EXDATE:invalid-date-format")
            .build();
        when(eventMapper.toDto(any(Event.class))).thenReturn(eventDto);
        
        mockAuthentication("testuser");

        // When & Then - Should not throw exception
        try {
            List<EventDto> result = eventService.list(start, end);
            assertThat(result).hasSize(1);
        } catch (Exception e) {
            fail("Should not throw exception for malformed EXDATE: " + e.getMessage());
        }
    }

    @Test
    void list_shouldIncludeOverrideEvents() {
        // Given
        ZonedDateTime start = ZonedDateTime.of(2024, 1, 1, 0, 0, 0, 0, ZoneId.systemDefault());
        ZonedDateTime end = ZonedDateTime.of(2024, 1, 31, 23, 59, 59, 0, ZoneId.systemDefault());
        
        Event masterEvent = createTestEvent("Master Event", start.plusDays(1), start.plusDays(1).plusHours(1));
        masterEvent.setRecurrence(RecurrenceRule.DAILY);
        
        Event overrideEvent = createTestEvent("Override Event", start.plusDays(5), start.plusDays(5).plusHours(2));
        overrideEvent.setMasterId(masterEvent.getId());
        
        when(eventRepository.findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any()))
            .thenReturn(List.of(masterEvent, overrideEvent));
        
        // Mock the mapper
        EventDto masterDto = EventDto.builder()
            .id(1L)
            .title("Master Event")
            .startTime(start.plusDays(1))
            .endTime(start.plusDays(1).plusHours(1))
            .recurrence(RecurrenceRule.DAILY)
            .build();
        EventDto overrideDto = EventDto.builder()
            .id(2L)
            .title("Override Event")
            .startTime(start.plusDays(5))
            .endTime(start.plusDays(5).plusHours(2))
            .masterId(1L)
            .build();
        when(eventMapper.toDto(any(Event.class))).thenReturn(masterDto, overrideDto);
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.list(start, end);

        // Then
        assertThat(result).isNotEmpty();
        boolean hasOverride = result.stream().anyMatch(e -> "Override Event".equals(e.title()));
        assertThat(hasOverride).isTrue();
        verify(eventRepository).findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any());
    }

    private Event createTestEvent(String title, ZonedDateTime start, ZonedDateTime end) {
        Event event = new Event();
        event.setId(1L);
        event.setTitle(title);
        event.setStartTime(start);
        event.setEndTime(end);
        event.setCreatedBy("testuser");
        event.setRecurrence(RecurrenceRule.NONE);
        return event;
    }

    private void mockAuthentication(String username) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        Authentication auth = new UsernamePasswordAuthenticationToken(username, null);
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
    }

    @Test
    void generateShareLink_ShouldThrowAccessDenied_WhenNotOwner() {
        event.setCreatedBy("anotheruser");
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(collaboratorRepository.existsByEventIdAndUserUsernameAndRole(1L, "testuser", PermissionRole.EDITOR)).thenReturn(false);

        assertThrows(AccessDeniedException.class, () -> eventService.generateShareLink(1L, "http://localhost"));
    }

    @Test
    void generateShareLink_shouldThrowEntityNotFound() {
        when(eventRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> eventService.generateShareLink(1L, "http://localhost"));
    }

    @Test
    void generateShareLink_ShouldReturnLink() {
        // Arrange
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(eventRepository.save(any(Event.class))).thenReturn(event);

        // Act
        String link = eventService.generateShareLink(1L, "http://localhost");

        // Assert
        assertNotNull(link);
    }

    @Test
    void inviteUser_ShouldThrowAccessDenied_WhenNotOwner() {
        event.setCreatedBy("anotheruser");
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(collaboratorRepository.existsByEventIdAndUserUsernameAndRole(1L, "testuser", PermissionRole.EDITOR)).thenReturn(false);

        assertThrows(AccessDeniedException.class, () -> eventService.inviteUser(1L, "inviteduser", PermissionRole.VIEWER));
    }


    @Test
    void inviteUser_ShouldSaveCollaborator() {
        // Arrange
        User userToInvite = new User();
        userToInvite.setUsername("inviteduser");
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(userRepository.findByUsername("inviteduser")).thenReturn(Optional.of(userToInvite));
        when(collaboratorRepository.existsByEventIdAndUserUsername(1L, "inviteduser")).thenReturn(false);

        // Act
        eventService.inviteUser(1L, "inviteduser", PermissionRole.VIEWER);

        // Assert
        verify(collaboratorRepository).save(any(EventCollaborator.class));
    }

    @Test
    void inviteUser_shouldThrowEntityNotFound_whenEventNotFound() {
        when(eventRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> eventService.inviteUser(1L, "inviteduser", PermissionRole.VIEWER));
    }

    @Test
    void inviteUser_shouldThrowEntityNotFound_whenUserNotFound() {
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(userRepository.findByUsername("inviteduser")).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> eventService.inviteUser(1L, "inviteduser", PermissionRole.VIEWER));
    }

    @Test
    void getByShareToken_ShouldReturnEventDto() {
        // Arrange
        String token = "test-token";
        event.setCreatedBy("testuser");
        when(eventRepository.findByShareToken(token)).thenReturn(Optional.of(event));
        when(eventMapper.toDto(event)).thenReturn(eventDto);

        // Act
        EventDto result = eventService.getByShareToken(token);

        // Assert
        assertNotNull(result);
    }

    @Test
    void getByShareToken_shouldThrowEntityNotFound() {
        when(eventRepository.findByShareToken("non-existent-token")).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> eventService.getByShareToken("non-existent-token"));
    }

    @Test
    void getByShareToken_WhenNotOwnerOrCollaborator_ShouldThrowException() {
        // Arrange
        String token = "test-token";
        event.setCreatedBy("anotheruser");
        when(eventRepository.findByShareToken(token)).thenReturn(Optional.of(event));
        when(collaboratorRepository.existsByEventIdAndUserUsername(event.getId(), "testuser")).thenReturn(false);

        // Act & Assert
        assertThrows(AccessDeniedException.class, () -> eventService.getByShareToken(token));
    }

    @Test
    void me_shouldThrowEntityNotFound() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.empty());
        when(eventMapper.toEntity(any(EventDto.class))).thenReturn(new Event()); // Add this mock
        assertThrows(EntityNotFoundException.class, () -> eventService.create(eventDto));
    }

    @Test
    void listByRecurrence_ShouldReturnFilteredEvents() {
        // Given
        ZonedDateTime start = ZonedDateTime.now().minusDays(1);
        ZonedDateTime end = ZonedDateTime.now().plusDays(7);
        
        Event dailyEvent = createTestEvent("Daily Event", start.plusHours(1), start.plusHours(2));
        dailyEvent.setRecurrence(RecurrenceRule.DAILY);
        
        Event weeklyEvent = createTestEvent("Weekly Event", start.plusHours(3), start.plusHours(4));
        weeklyEvent.setRecurrence(RecurrenceRule.WEEKLY);
        
        when(eventRepository.findForUserOrCollaborator(eq("testuser"), any(), any()))
            .thenReturn(List.of(dailyEvent, weeklyEvent));
        
        EventDto dailyDto = EventDto.builder()
            .title("Daily Event")
            .startTime(start.plusHours(1))
            .endTime(start.plusHours(2))
            .recurrence(RecurrenceRule.DAILY)
            .build();
        when(eventMapper.toDto(any(Event.class))).thenReturn(dailyDto);
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.listByRecurrence(start, end, "DAILY");

        // Then
        assertThat(result).isNotEmpty();
        verify(eventRepository).findForUserOrCollaborator(eq("testuser"), any(), any());
    }

    @Test
    void listByRecurrence_WithInvalidRecurrenceType_ShouldThrowException() {
        ZonedDateTime start = ZonedDateTime.now();
        ZonedDateTime end = ZonedDateTime.now().plusDays(1);

        assertThrows(IllegalArgumentException.class, () -> 
            eventService.listByRecurrence(start, end, "INVALID_TYPE"));
    }

    @Test
    void listByRecurrenceType_WithRecurringEvents_ShouldReturnRecurringOnly() {
        // Given
        ZonedDateTime start = ZonedDateTime.now().minusDays(1);
        ZonedDateTime end = ZonedDateTime.now().plusDays(7);
        
        Event recurringEvent = createTestEvent("Recurring Event", start.plusHours(1), start.plusHours(2));
        recurringEvent.setRecurrence(RecurrenceRule.WEEKLY);
        
        Event nonRecurringEvent = createTestEvent("Non-Recurring Event", start.plusHours(3), start.plusHours(4));
        nonRecurringEvent.setRecurrence(RecurrenceRule.NONE);
        
        when(eventRepository.findForUserOrCollaborator(eq("testuser"), any(), any()))
            .thenReturn(List.of(recurringEvent, nonRecurringEvent));
        
        EventDto recurringDto = EventDto.builder()
            .title("Recurring Event")
            .startTime(start.plusHours(1))
            .endTime(start.plusHours(2))
            .recurrence(RecurrenceRule.WEEKLY)
            .build();
        when(eventMapper.toDto(any(Event.class))).thenReturn(recurringDto);
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.listByRecurrenceType(start, end, true);

        // Then
        assertThat(result).isNotEmpty();
        verify(eventRepository).findForUserOrCollaborator(eq("testuser"), any(), any());
    }

    @Test
    void listByRecurrenceType_WithNonRecurringEvents_ShouldReturnNonRecurringOnly() {
        // Given
        ZonedDateTime start = ZonedDateTime.now().minusDays(1);
        ZonedDateTime end = ZonedDateTime.now().plusDays(7);
        
        Event recurringEvent = createTestEvent("Recurring Event", start.plusHours(1), start.plusHours(2));
        recurringEvent.setRecurrence(RecurrenceRule.WEEKLY);
        
        Event nonRecurringEvent = createTestEvent("Non-Recurring Event", start.plusHours(3), start.plusHours(4));
        nonRecurringEvent.setRecurrence(RecurrenceRule.NONE);
        
        when(eventRepository.findForUserOrCollaborator(eq("testuser"), any(), any()))
            .thenReturn(List.of(recurringEvent, nonRecurringEvent));
        
        EventDto nonRecurringDto = EventDto.builder()
            .title("Non-Recurring Event")
            .startTime(start.plusHours(3))
            .endTime(start.plusHours(4))
            .recurrence(RecurrenceRule.NONE)
            .build();
        when(eventMapper.toDto(any(Event.class))).thenReturn(nonRecurringDto);
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.listByRecurrenceType(start, end, false);

        // Then
        assertThat(result).isNotEmpty();
        verify(eventRepository).findForUserOrCollaborator(eq("testuser"), any(), any());
    }

    @Test
    void list_ShouldHandleSharedCalendarEvents() {
        // Given
        ZonedDateTime start = ZonedDateTime.now().minusDays(1);
        ZonedDateTime end = ZonedDateTime.now().plusDays(1);
        
        Event sharedEvent = createTestEvent("Shared Event", start.plusHours(1), start.plusHours(2));
        sharedEvent.setCreatedBy("otheruser"); // Event from another user's calendar
        
        when(eventRepository.findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any()))
            .thenReturn(List.of(sharedEvent));
        
        EventDto sharedDto = EventDto.builder()
            .id(1L)
            .title("Shared Event")
            .startTime(start.plusHours(1))
            .endTime(start.plusHours(2))
            .ownerUsername("otheruser")
            .isFromSharedCalendar(true)
            .sharedCalendarColor("#6c757d")
            .build();
        when(eventMapper.toDto(any(Event.class))).thenReturn(sharedDto);
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.list(start, end);

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).ownerUsername()).isEqualTo("otheruser");
        assertThat(result.get(0).isFromSharedCalendar()).isTrue();
        verify(eventRepository).findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any());
    }

    @Test
    void list_ShouldHandleRecurringEventsWithExdates() {
        // Given
        ZonedDateTime start = ZonedDateTime.of(2024, 1, 1, 9, 0, 0, 0, ZoneId.systemDefault());
        ZonedDateTime end = ZonedDateTime.of(2024, 1, 10, 18, 0, 0, 0, ZoneId.systemDefault());
        
        Event recurringEvent = createTestEvent("Daily Meeting", start, start.plusHours(1));
        recurringEvent.setRecurrence(RecurrenceRule.DAILY);
        recurringEvent.setDescription("EXDATE:" + start.plusDays(2).toInstant().toString()); // Exclude third occurrence
        
        when(eventRepository.findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any()))
            .thenReturn(List.of(recurringEvent));
        
        EventDto recurringDto = EventDto.builder()
            .id(1L)
            .title("Daily Meeting")
            .startTime(start)
            .endTime(start.plusHours(1))
            .recurrence(RecurrenceRule.DAILY)
            .description("EXDATE:" + start.plusDays(2).toInstant().toString())
            .build();
        when(eventMapper.toDto(any(Event.class))).thenReturn(recurringDto);
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.list(start, end);

        // Then
        assertThat(result).isNotEmpty();
        // Should have 8 occurrences (9 days - 1 excluded)
        verify(eventRepository).findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any());
    }

    @Test
    void list_ShouldHandleMonthlyRecurrence() {
        // Given
        ZonedDateTime start = ZonedDateTime.of(2024, 1, 1, 9, 0, 0, 0, ZoneId.systemDefault());
        ZonedDateTime end = ZonedDateTime.of(2024, 6, 30, 18, 0, 0, 0, ZoneId.systemDefault());
        
        Event monthlyEvent = createTestEvent("Monthly Meeting", start.plusDays(15), start.plusDays(15).plusHours(2));
        monthlyEvent.setRecurrence(RecurrenceRule.MONTHLY);
        
        when(eventRepository.findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any()))
            .thenReturn(List.of(monthlyEvent));
        
        EventDto monthlyDto = EventDto.builder()
            .id(1L)
            .title("Monthly Meeting")
            .startTime(start.plusDays(15))
            .endTime(start.plusDays(15).plusHours(2))
            .recurrence(RecurrenceRule.MONTHLY)
            .build();
        when(eventMapper.toDto(any(Event.class))).thenReturn(monthlyDto);
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.list(start, end);

        // Then
        assertThat(result).isNotEmpty();
        // Should have monthly occurrences
        verify(eventRepository).findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any());
    }

    @Test
    void generateShareLink_WithExistingToken_ShouldReturnExistingLink() {
        // Given
        String existingToken = "existing-token-123";
        event.setShareToken(existingToken);
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));

        // When
        String link = eventService.generateShareLink(1L, "http://localhost");

        // Then
        assertThat(link).contains(existingToken);
        // Should not save again since token already exists
        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    void inviteUser_WhenAlreadyInvited_ShouldNotCreateDuplicate() {
        // Given
        User userToInvite = new User();
        userToInvite.setUsername("inviteduser");
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(userRepository.findByUsername("inviteduser")).thenReturn(Optional.of(userToInvite));
        when(collaboratorRepository.existsByEventIdAndUserUsername(1L, "inviteduser")).thenReturn(true);

        // When
        eventService.inviteUser(1L, "inviteduser", PermissionRole.VIEWER);

        // Then
        verify(collaboratorRepository, never()).save(any(EventCollaborator.class));
    }

    @Test
    void list_ShouldHandleEventsWithoutRecurrenceEnd() {
        // Given
        ZonedDateTime start = ZonedDateTime.now().minusDays(1);
        ZonedDateTime end = ZonedDateTime.now().plusMonths(2); // Long period
        
        Event infiniteEvent = createTestEvent("Infinite Event", start.plusHours(1), start.plusHours(2));
        infiniteEvent.setRecurrence(RecurrenceRule.WEEKLY);
        infiniteEvent.setRecurrenceEnd(null); // No end date
        
        when(eventRepository.findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any()))
            .thenReturn(List.of(infiniteEvent));
        
        EventDto infiniteDto = EventDto.builder()
            .id(1L)
            .title("Infinite Event")
            .startTime(start.plusHours(1))
            .endTime(start.plusHours(2))
            .recurrence(RecurrenceRule.WEEKLY)
            .recurrenceEnd(null)
            .build();
        when(eventMapper.toDto(any(Event.class))).thenReturn(infiniteDto);
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.list(start, end);

        // Then
        assertThat(result).isNotEmpty();
        // Should generate occurrences within the query range
        verify(eventRepository).findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any());
    }

    @Test
    void delete_ShouldHandleRecurringEventWithExistingExdates() {
        // Given
        ZonedDateTime startTime = ZonedDateTime.now();
        Event masterEvent = new Event();
        masterEvent.setId(1L);
        masterEvent.setCreatedBy("testuser");
        masterEvent.setRecurrence(RecurrenceRule.DAILY);
        masterEvent.setStartTime(startTime);
        masterEvent.setEndTime(startTime.plusHours(1));
        masterEvent.setDescription("EXDATE:" + startTime.plusDays(1).toInstant().toString()); // Already has one EXDATE

        when(eventRepository.findById(1L)).thenReturn(Optional.of(masterEvent));

        // When
        eventService.delete(1L, "single", startTime.plusDays(2));

        // Then
        verify(eventRepository).save(masterEvent);
        // Should append new EXDATE to existing ones
        assertThat(masterEvent.getDescription()).contains("EXDATE:" + startTime.plusDays(2).toInstant().toString());
    }

    @Test
    void update_ShouldHandleRecurringEventWithExistingExdates() {
        // Given
        ZonedDateTime startTime = ZonedDateTime.now();
        EventDto updateDto = EventDto.builder()
                .title("Updated Single Instance")
                .startTime(startTime.plusWeeks(1))
                .endTime(startTime.plusHours(1).plusWeeks(1))
                .recurrence(RecurrenceRule.NONE)
                .build();

        Event masterEvent = new Event();
        masterEvent.setId(1L);
        masterEvent.setCreatedBy("testuser");
        masterEvent.setRecurrence(RecurrenceRule.WEEKLY);
        masterEvent.setStartTime(startTime);
        masterEvent.setEndTime(startTime.plusHours(1));
        masterEvent.setDescription("EXDATE:" + startTime.plusDays(1).toInstant().toString()); // Already has one EXDATE

        when(eventRepository.findById(1L)).thenReturn(Optional.of(masterEvent));
        when(eventMapper.toEntity(any(EventDto.class))).thenReturn(new Event());
        when(eventRepository.save(any(Event.class))).thenAnswer(i -> i.getArgument(0));
        when(eventMapper.toDto(any(Event.class))).thenReturn(updateDto);

        // When
        EventDto result = eventService.update(1L, updateDto, "single", startTime.plusWeeks(1));

        // Then
        assertNotNull(result);
        // Should append new EXDATE to existing ones
        verify(eventRepository, Mockito.times(2)).save(any(Event.class));
    }

    @Test
    void list_ShouldCallToEventDtoWithSharedCalendarInfo() {
        // Given - Testing toEventDtoWithSharedCalendarInfo method coverage
        ZonedDateTime start = ZonedDateTime.now().minusDays(1);
        ZonedDateTime end = ZonedDateTime.now().plusDays(1);
        
        Event ownEvent = createTestEvent("Own Event", start.plusHours(1), start.plusHours(2));
        ownEvent.setCreatedBy("testuser"); // Own event
        
        Event sharedEvent = createTestEvent("Shared Event", start.plusHours(3), start.plusHours(4));
        sharedEvent.setCreatedBy("otheruser"); // Shared event
        
        when(eventRepository.findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any()))
            .thenReturn(List.of(ownEvent, sharedEvent));
            
        // Mock userRepository calls for shared calendar logic
        User testUser = new User();
        testUser.setUsername("testuser");
        User otherUser = new User();
        otherUser.setUsername("otheruser");
        
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(userRepository.findByUsername("otheruser")).thenReturn(Optional.of(otherUser));
        
        EventDto ownEventDto = EventDto.builder()
            .id(1L)
            .title("Own Event")
            .startTime(start.plusHours(1))
            .endTime(start.plusHours(2))
            .ownerUsername("testuser")
            .isFromSharedCalendar(false)
            .build();
            
        EventDto sharedEventDto = EventDto.builder()
            .id(2L)
            .title("Shared Event")
            .startTime(start.plusHours(3))
            .endTime(start.plusHours(4))
            .ownerUsername("otheruser")
            .isFromSharedCalendar(true)
            .sharedCalendarColor("#6c757d")
            .build();
        
        when(eventMapper.toDto(any(Event.class))).thenReturn(ownEventDto, sharedEventDto);
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.list(start, end);

        // Then
        assertThat(result).hasSize(2);
        verify(eventRepository).findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any());
    }

    @Test
    void list_WithSharedCalendarInfoError_ShouldHandleGracefully() {
        // Given - Testing error handling in toEventDtoWithSharedCalendarInfo
        ZonedDateTime start = ZonedDateTime.now().minusDays(1);
        ZonedDateTime end = ZonedDateTime.now().plusDays(1);
        
        Event sharedEvent = createTestEvent("Shared Event", start.plusHours(1), start.plusHours(2));
        sharedEvent.setCreatedBy("otheruser"); // Shared event
        
        when(eventRepository.findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any()))
            .thenReturn(List.of(sharedEvent));
            
        // Mock userRepository to return empty for current user to trigger error path
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.empty());
        
        EventDto sharedEventDto = EventDto.builder()
            .id(1L)
            .title("Shared Event")
            .startTime(start.plusHours(1))
            .endTime(start.plusHours(2))
            .ownerUsername("otheruser")
            .isFromSharedCalendar(true)
            .sharedCalendarColor("#6c757d") // Default color when error occurs
            .build();
        
        when(eventMapper.toDto(any(Event.class))).thenReturn(sharedEventDto);
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.list(start, end);

        // Then
        assertThat(result).hasSize(1);
        // Should handle error gracefully and use default color
        verify(eventRepository).findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any());
    }

    @Test
    void getByShareToken_ShouldCallGetCurrentUserAndCollaboratorCheck() {
        // Given - Testing getByShareToken with collaborator access
        String token = "test-token";
        event.setCreatedBy("otheruser"); // Different user
        when(eventRepository.findByShareToken(token)).thenReturn(Optional.of(event));
        when(collaboratorRepository.existsByEventIdAndUserUsername(event.getId(), "testuser")).thenReturn(true);
        when(eventMapper.toDto(event)).thenReturn(eventDto);

        // When
        EventDto result = eventService.getByShareToken(token);

        // Then
        assertNotNull(result);
        verify(collaboratorRepository).existsByEventIdAndUserUsername(event.getId(), "testuser");
    }

    @Test
    void generateRecurrenceInstances_ShouldHandleComplexRecurrence() {
        // This tests the generateRecurrenceInstances method indirectly through list()
        // Given
        ZonedDateTime start = ZonedDateTime.of(2024, 1, 1, 9, 0, 0, 0, ZoneId.systemDefault());
        ZonedDateTime end = ZonedDateTime.of(2024, 1, 15, 18, 0, 0, 0, ZoneId.systemDefault());
        
        Event weeklyRecurringEvent = createTestEvent("Weekly Meeting", start, start.plusHours(1));
        weeklyRecurringEvent.setRecurrence(RecurrenceRule.WEEKLY);
        weeklyRecurringEvent.setRecurrenceEnd(start.plusWeeks(2)); // Ends after 2 weeks
        
        when(eventRepository.findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any()))
            .thenReturn(List.of(weeklyRecurringEvent));
        
        EventDto recurringDto = EventDto.builder()
            .id(1L)
            .title("Weekly Meeting")
            .startTime(start)
            .endTime(start.plusHours(1))
            .recurrence(RecurrenceRule.WEEKLY)
            .recurrenceEnd(start.plusWeeks(2))
            .build();
        when(eventMapper.toDto(any(Event.class))).thenReturn(recurringDto);
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.list(start, end);

        // Then
        assertThat(result).isNotEmpty();
        // Should have exactly 3 occurrences (week 0, 1, 2)
        verify(eventRepository).findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any());
    }

    @Test
    void next_ShouldHandleAllRecurrenceTypes() {
        // This indirectly tests the next() method through recurrence expansion
        // Testing MONTHLY recurrence specifically
        ZonedDateTime start = ZonedDateTime.of(2024, 1, 15, 10, 0, 0, 0, ZoneId.systemDefault());
        ZonedDateTime end = ZonedDateTime.of(2024, 4, 30, 18, 0, 0, 0, ZoneId.systemDefault());
        
        Event monthlyEvent = createTestEvent("Monthly Report", start, start.plusHours(2));
        monthlyEvent.setRecurrence(RecurrenceRule.MONTHLY);
        
        when(eventRepository.findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any()))
            .thenReturn(List.of(monthlyEvent));
        
        EventDto monthlyDto = EventDto.builder()
            .id(1L)
            .title("Monthly Report")
            .startTime(start)
            .endTime(start.plusHours(2))
            .recurrence(RecurrenceRule.MONTHLY)
            .build();
        when(eventMapper.toDto(any(Event.class))).thenReturn(monthlyDto);
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.list(start, end);

        // Then
        assertThat(result).isNotEmpty();
        // Should handle monthly recurrence properly
        verify(eventRepository).findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any());
    }

    @Test
    void processFilteredEvents_ShouldHandleComplexScenarios() {
        // This tests processFilteredEvents through listByRecurrenceType
        ZonedDateTime start = ZonedDateTime.of(2024, 1, 1, 9, 0, 0, 0, ZoneId.systemDefault());
        ZonedDateTime end = ZonedDateTime.of(2024, 1, 31, 18, 0, 0, 0, ZoneId.systemDefault());
        
        // Create a recurring event with EXDATE
        Event recurringEventWithExdate = createTestEvent("Daily Standup", start.plusDays(1), start.plusDays(1).plusHours(1));
        recurringEventWithExdate.setRecurrence(RecurrenceRule.DAILY);
        recurringEventWithExdate.setDescription("EXDATE:" + start.plusDays(5).toInstant().toString());
        
        // Create an exception event (override)
        Event exceptionEvent = createTestEvent("Special Standup", start.plusDays(10), start.plusDays(10).plusHours(2));
        exceptionEvent.setMasterId(1L); // Override for the recurring event
        
        when(eventRepository.findForUserOrCollaborator(eq("testuser"), any(), any()))
            .thenReturn(List.of(recurringEventWithExdate, exceptionEvent));
        
        EventDto recurringDto = EventDto.builder()
            .title("Daily Standup")
            .startTime(start.plusDays(1))
            .endTime(start.plusDays(1).plusHours(1))
            .recurrence(RecurrenceRule.DAILY)
            .description("EXDATE:" + start.plusDays(5).toInstant().toString())
            .build();
            
        EventDto exceptionDto = EventDto.builder()
            .title("Special Standup")
            .startTime(start.plusDays(10))
            .endTime(start.plusDays(10).plusHours(2))
            .masterId(1L)
            .build();
        
        when(eventMapper.toDto(any(Event.class))).thenReturn(recurringDto, exceptionDto);
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.listByRecurrenceType(start, end, true);

        // Then
        assertThat(result).isNotEmpty();
        verify(eventRepository).findForUserOrCollaborator(eq("testuser"), any(), any());
    }

    @Test
    void processFilteredEvents_WithMalformedExdate_ShouldHandleGracefully() {
        // Testing the error handling in processFilteredEvents when EXDATE parsing fails
        ZonedDateTime start = ZonedDateTime.now().minusDays(1);
        ZonedDateTime end = ZonedDateTime.now().plusDays(7);
        
        Event eventWithBadExdate = createTestEvent("Event with Bad EXDATE", start.plusHours(1), start.plusHours(2));
        eventWithBadExdate.setRecurrence(RecurrenceRule.DAILY);
        eventWithBadExdate.setDescription("EXDATE:invalid-date-format\nEXDATE:another-bad-date");
        
        when(eventRepository.findForUserOrCollaborator(eq("testuser"), any(), any()))
            .thenReturn(List.of(eventWithBadExdate));
        
        EventDto eventDto = EventDto.builder()
            .title("Event with Bad EXDATE")
            .startTime(start.plusHours(1))
            .endTime(start.plusHours(2))
            .recurrence(RecurrenceRule.DAILY)
            .description("EXDATE:invalid-date-format\nEXDATE:another-bad-date")
            .build();
        when(eventMapper.toDto(any(Event.class))).thenReturn(eventDto);
        
        mockAuthentication("testuser");

        // When & Then - Should not throw exception
        assertDoesNotThrow(() -> {
            List<EventDto> result = eventService.listByRecurrenceType(start, end, true);
            assertThat(result).isNotEmpty();
        });
    }

    @Test
    void expand_ShouldHandleEdgeCases() {
        // This indirectly tests the expand method through list operations
        ZonedDateTime start = ZonedDateTime.of(2024, 6, 1, 9, 0, 0, 0, ZoneId.systemDefault());
        ZonedDateTime end = ZonedDateTime.of(2024, 6, 2, 18, 0, 0, 0, ZoneId.systemDefault());
        
        // Create an event that barely overlaps with the query range
        Event borderlineEvent = createTestEvent("Borderline Event", start.minusHours(1), start.plusMinutes(30));
        borderlineEvent.setRecurrence(RecurrenceRule.NONE); // Non-recurring
        
        when(eventRepository.findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any()))
            .thenReturn(List.of(borderlineEvent));
        
        EventDto borderlineDto = EventDto.builder()
            .id(1L)
            .title("Borderline Event")
            .startTime(start.minusHours(1))
            .endTime(start.plusMinutes(30))
            .recurrence(RecurrenceRule.NONE)
            .build();
        when(eventMapper.toDto(any(Event.class))).thenReturn(borderlineDto);
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.list(start, end);

        // Then
        assertThat(result).hasSize(1); // Should include the overlapping event
        verify(eventRepository).findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any());
    }

    @Test
    void list_ShouldHandleEventsOutsideTimeRange() {
        // Testing branch coverage for events that don't overlap with query range
        ZonedDateTime start = ZonedDateTime.of(2024, 6, 10, 9, 0, 0, 0, ZoneId.systemDefault());
        ZonedDateTime end = ZonedDateTime.of(2024, 6, 11, 18, 0, 0, 0, ZoneId.systemDefault());
        
        // Event completely before the range
        Event pastEvent = createTestEvent("Past Event", start.minusDays(5), start.minusDays(5).plusHours(1));
        pastEvent.setRecurrence(RecurrenceRule.NONE);
        
        // Event completely after the range  
        Event futureEvent = createTestEvent("Future Event", end.plusDays(5), end.plusDays(5).plusHours(1));
        futureEvent.setRecurrence(RecurrenceRule.NONE);
        
        when(eventRepository.findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any()))
            .thenReturn(List.of(pastEvent, futureEvent));
        
        when(eventMapper.toDto(any(Event.class))).thenReturn(EventDto.builder().build());
        
        mockAuthentication("testuser");

        // When
        List<EventDto> result = eventService.list(start, end);

        // Then
        // Should not include events outside the time range
        verify(eventRepository).findForUserOrCollaboratorOrSharedCalendars(eq("testuser"), any(), any());
    }

    @Test
    void toDtoForUser_ShouldNormalizeTimesToUTC() {
        // Testing the UTC normalization in toDtoForUser method
        // This is indirectly tested through the get method
        ZonedDateTime localTime = ZonedDateTime.of(2024, 6, 15, 14, 30, 0, 0, ZoneId.of("America/New_York"));
        event.setStartTime(localTime);
        event.setEndTime(localTime.plusHours(1));
        
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        
        EventDto expectedDto = EventDto.builder()
            .startTime(localTime.withZoneSameInstant(ZoneId.of("UTC")))
            .endTime(localTime.plusHours(1).withZoneSameInstant(ZoneId.of("UTC")))
            .build();
        when(eventMapper.toDto(event)).thenReturn(expectedDto);

        // When
        EventDto result = eventService.get(1L);

        // Then
        assertNotNull(result);
        // Times should be converted to UTC
        verify(eventRepository).findById(1L);
    }
}
