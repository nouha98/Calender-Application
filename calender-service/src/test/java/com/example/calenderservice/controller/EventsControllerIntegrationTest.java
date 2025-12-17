
package com.example.calenderservice.controller;

import com.example.calender.model.EventBase;
import com.example.calender.model.RecurrenceRule;
import com.example.calenderservice.Dto.EventDto;
import com.example.calenderservice.entity.User;
import com.example.calenderservice.repository.EventRepository;
import com.example.calenderservice.repository.UserRepository;
import com.example.calenderservice.repository.TagRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.annotation.Rollback;

import java.time.ZonedDateTime;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.test.web.servlet.result.MockMvcResultHandlers;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.Authentication;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import com.example.calenderservice.entity.Tag;
import com.example.calenderservice.Dto.TagDto;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:testdb",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
class EventsControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TagRepository tagRepository;

    private User testUser;
    private Tag testTag;

    @BeforeEach
    void setUp() {
        // Create fresh test data for each test
        testUser = new User();
        testUser.setUsername("testuser");
        testUser.setEmail("test@example.com");
        testUser.setPassword("hashedpassword");
        testUser.setTimezone("UTC");
        testUser.setEnabled(true);
        testUser = userRepository.save(testUser);
        
        testTag = new Tag();
        testTag.setName("Test Tag");
        testTag.setColor("#FF0000");
        testTag.setUser(testUser);
        testTag = tagRepository.save(testTag);
        
        SecurityContextHolder.setContext(createSecurityContext(testUser.getUsername()));
    }
    
    private SecurityContext createSecurityContext(String username) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        Authentication auth = new UsernamePasswordAuthenticationToken(username, null);
        context.setAuthentication(auth);
        return context;
    }

    @AfterEach
    void tearDown() {
        // Delete in correct order to respect foreign key constraints
        eventRepository.deleteAll();
        tagRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    @WithMockUser(username = "testuser")
    void createEvent_ShouldReturnCreatedEvent() throws Exception {        
        EventBase requestDto = new EventBase();
        requestDto.setTitle("Test Event");
        requestDto.setDescription("Test Description");
        requestDto.setStartTime(ZonedDateTime.now().plusDays(1));
        requestDto.setEndTime(ZonedDateTime.now().plusDays(1).plusHours(1));
        requestDto.setRecurrence(RecurrenceRule.NONE);

        mockMvc.perform(post("/events")
                        .param("tagId", testTag.getId().toString())  // Tag ID as query parameter
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestDto)))
                .andDo(MockMvcResultHandlers.print())  // Add debug output
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Test Event"))
                .andExpect(jsonPath("$.description").value("Test Description"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void updateEvent_ShouldReturnUpdatedEvent() throws Exception {
        com.example.calenderservice.entity.Event event = new com.example.calenderservice.entity.Event();
        event.setCreatedBy(testUser.getUsername());
        event.setTitle("Old Title");
        event.setStartTime(ZonedDateTime.now());
        event.setEndTime(ZonedDateTime.now().plusHours(1));
        event.setRecurrence(com.example.calenderservice.entity.RecurrenceRule.NONE); // Set required field
        eventRepository.save(event);

        EventBase requestDto = new EventBase();
        requestDto.setTitle("Updated Title");
        requestDto.setDescription("Updated Description");
        requestDto.setLocation("Updated Location");
        requestDto.setStartTime(event.getStartTime());
        requestDto.setEndTime(event.getEndTime());
        requestDto.setRecurrence(RecurrenceRule.NONE);

        mockMvc.perform(put("/events/{id}", event.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(requestDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated Title"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void deleteEvent_ShouldReturnNoContent() throws Exception {
        com.example.calenderservice.entity.Event event = new com.example.calenderservice.entity.Event();
        event.setCreatedBy(testUser.getUsername());
        event.setTitle("To Be Deleted");
        event.setStartTime(ZonedDateTime.now());
        event.setEndTime(ZonedDateTime.now().plusHours(1));
        event.setRecurrence(com.example.calenderservice.entity.RecurrenceRule.NONE); // Set required field
        eventRepository.save(event);

        mockMvc.perform(delete("/events/{id}", event.getId()))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(username = "testuser")
    void getEventById_ShouldReturnEvent() throws Exception {
        com.example.calenderservice.entity.Event event = new com.example.calenderservice.entity.Event();
        event.setCreatedBy(testUser.getUsername());
        event.setTitle("Test Event");
        event.setStartTime(ZonedDateTime.now());
        event.setEndTime(ZonedDateTime.now().plusHours(1));
        event.setRecurrence(com.example.calenderservice.entity.RecurrenceRule.NONE); // Set required field
        eventRepository.save(event);

        mockMvc.perform(get("/events/{id}", event.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Test Event"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void getAllEvents_ShouldReturnListOfEvents() throws Exception {
        com.example.calenderservice.entity.Event event = new com.example.calenderservice.entity.Event();
        event.setCreatedBy(testUser.getUsername());
        event.setTitle("Test Event");
        event.setStartTime(ZonedDateTime.now());
        event.setEndTime(ZonedDateTime.now().plusHours(1));
        event.setRecurrence(com.example.calenderservice.entity.RecurrenceRule.NONE); // Set required field
        eventRepository.save(event);

        mockMvc.perform(get("/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.[0].title").value("Test Event"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void createRecurringEvent_ShouldReturnCreatedEvent() throws Exception {
        ZonedDateTime startTime = ZonedDateTime.now();
        ZonedDateTime endTime = startTime.plusHours(1);

        EventBase requestDto = new EventBase();
        requestDto.setTitle("Weekly Meeting");
        requestDto.setDescription("Recurring team meeting");
        requestDto.setLocation("Conference Room");
        requestDto.setStartTime(startTime);
        requestDto.setEndTime(endTime);
        requestDto.setRecurrence(RecurrenceRule.WEEKLY);
        requestDto.setRecurrenceEnd(startTime.plusWeeks(4));

        mockMvc.perform(post("/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(requestDto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.title").value("Weekly Meeting"))
                .andExpect(jsonPath("$.recurrence").value("WEEKLY"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void getAllEventsWithRecurrenceFilter_ShouldReturnFilteredEvents() throws Exception {
        // Create a non-recurring event
        com.example.calenderservice.entity.Event nonRecurringEvent = new com.example.calenderservice.entity.Event();
        nonRecurringEvent.setCreatedBy(testUser.getUsername());
        nonRecurringEvent.setTitle("One-time Event");
        nonRecurringEvent.setStartTime(ZonedDateTime.now());
        nonRecurringEvent.setEndTime(ZonedDateTime.now().plusHours(1));
        nonRecurringEvent.setRecurrence(com.example.calenderservice.entity.RecurrenceRule.NONE);
        eventRepository.save(nonRecurringEvent);

        // Create a recurring event
        com.example.calenderservice.entity.Event recurringEvent = new com.example.calenderservice.entity.Event();
        recurringEvent.setCreatedBy(testUser.getUsername());
        recurringEvent.setTitle("Daily Standup");
        recurringEvent.setStartTime(ZonedDateTime.now());
        recurringEvent.setEndTime(ZonedDateTime.now().plusMinutes(30));
        recurringEvent.setRecurrence(com.example.calenderservice.entity.RecurrenceRule.DAILY);
        eventRepository.save(recurringEvent);

        // Test filtering by recurring events
        mockMvc.perform(get("/events")
                .param("recurrence", "recurring"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.[0].title").value("Daily Standup"));

        // Test filtering by specific recurrence type
        mockMvc.perform(get("/events")
                .param("recurrence", "daily"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.[0].title").value("Daily Standup"));
    }
}
