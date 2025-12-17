
package com.example.calenderservice.controller;

import com.example.calenderservice.entity.Event;
import com.example.calenderservice.entity.User;
import com.example.calenderservice.repository.EventRepository;
import com.example.calenderservice.repository.UserRepository;
import com.example.calenderservice.repository.TagRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.TestPropertySource;

import java.time.ZonedDateTime;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:testdb",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
public class EventShareControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private TagRepository tagRepository;

    private User testUser;
    private Event testEvent;

    @BeforeEach
    void setUp() {
        // Delete in correct order to respect foreign key constraints
        eventRepository.deleteAll();
        tagRepository.deleteAll();
        userRepository.deleteAll();

        testUser = new User();
        testUser.setUsername("testuser");
        testUser.setPassword("password");
        testUser.setEmail("testuser@example.com");
        testUser.setTimezone("UTC");
        testUser.setEnabled(true);
        testUser = userRepository.save(testUser);

        testEvent = new Event();
        testEvent.setTitle("Test Event");
        testEvent.setCreatedBy("testuser");
        testEvent.setStartTime(ZonedDateTime.now());
        testEvent.setEndTime(ZonedDateTime.now().plusHours(1));
        testEvent.setRecurrence(com.example.calenderservice.entity.RecurrenceRule.NONE); // Set required field
        testEvent = eventRepository.save(testEvent);
    }

    @Test
    @WithMockUser(username = "testuser")
    void createShareLink_ShouldReturnShareLink() throws Exception {
        mockMvc.perform(post("/events/" + testEvent.getId() + "/share")
                .header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/events/shared/")));
    }

    @Test
    @WithMockUser(username = "testuser")
    void invite_ShouldReturnOk() throws Exception {
        User collaborator = new User();
        collaborator.setUsername("collaborator");
        collaborator.setPassword("password");
        collaborator.setEmail("collaborator@example.com");
        collaborator.setTimezone("UTC");
        collaborator.setEnabled(true);
        collaborator = userRepository.save(collaborator);

        EventShareController.InviteRequest request = new EventShareController.InviteRequest("collaborator", com.example.calenderservice.entity.PermissionRole.VIEWER);

        mockMvc.perform(post("/events/" + testEvent.getId() + "/invite")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "testuser")
    void getShared_ShouldReturnEvent() throws Exception {
        testEvent.setShareToken(UUID.randomUUID().toString());
        eventRepository.save(testEvent);

        mockMvc.perform(get("/events/shared/" + testEvent.getShareToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(testEvent.getId()))
                .andExpect(jsonPath("$.title").value("Test Event"));
    }
}
