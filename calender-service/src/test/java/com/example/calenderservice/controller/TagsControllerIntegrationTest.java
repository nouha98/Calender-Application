
package com.example.calenderservice.controller;

import com.example.calenderservice.Dto.TagDto;
import com.example.calenderservice.entity.Tag;
import com.example.calenderservice.entity.User;
import com.example.calenderservice.repository.TagRepository;
import com.example.calenderservice.repository.UserRepository;
import com.example.calenderservice.repository.EventRepository;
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
import org.springframework.test.web.servlet.result.MockMvcResultHandlers;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:testdb",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
public class TagsControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TagRepository tagRepository;

    @Autowired
    private EventRepository eventRepository;

    private User testUser;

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
    void createTag_ShouldReturnCreatedTag() throws Exception {
        TagDto requestDto = new TagDto(null, "Work", "#ff0000");

        mockMvc.perform(post("/tags")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(requestDto)))
                .andDo(MockMvcResultHandlers.print())  // Add debug output
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Work"))
                .andExpect(jsonPath("$.color").value("#ff0000"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void listTags_ShouldReturnListOfTags() throws Exception {
        Tag tag = new Tag(null, "Personal", "#00ff00", testUser);
        tagRepository.save(tag);

        mockMvc.perform(get("/tags"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.[0].name").value("Personal"))
                .andExpect(jsonPath("$.[0].color").value("#00ff00"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void updateTag_ShouldReturnUpdatedTag() throws Exception {
        Tag tag = new Tag(null, "Old Name", "#0000ff", testUser);
        tagRepository.save(tag);

        TagDto requestDto = new TagDto(null, "Updated Name", "#ffff00");

        mockMvc.perform(put("/tags/" + tag.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(requestDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Name"))
                .andExpect(jsonPath("$.color").value("#ffff00"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void deleteTag_ShouldReturnNoContent() throws Exception {
        Tag tag = new Tag(null, "To Be Deleted", "#ffffff", testUser);
        tagRepository.save(tag);

        mockMvc.perform(delete("/tags/" + tag.getId()))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(username = "testuser")
    void getTagById_ShouldReturnTag() throws Exception {
        Tag tag = new Tag(null, "Test Tag", "#123456", testUser);
        tagRepository.save(tag);

        mockMvc.perform(get("/tags/" + tag.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Test Tag"))
                .andExpect(jsonPath("$.color").value("#123456"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void createTag_WithInvalidColor_ShouldReturnBadRequest() throws Exception {
        // TagDto constructor doesn't have validation, so we send a raw JSON string
        String invalidTagJson = "{\"name\":\"Invalid Tag\",\"color\":\"not-a-color\"}";

        mockMvc.perform(post("/tags")
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidTagJson))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "testuser")
    void updateNonExistentTag_ShouldReturnNotFound() throws Exception {
        TagDto requestDto = new TagDto(null, "Updated Name", "#ffff00");

        mockMvc.perform(put("/tags/999")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(requestDto)))
                .andExpect(status().isNotFound());
    }
}
