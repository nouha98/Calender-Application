package com.example.calenderservice.controller;

import com.example.calenderservice.Dto.*;
import com.example.calenderservice.service.AvailabilityService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
class AvailabilityControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AvailabilityService availabilityService;

    @Autowired
    private ObjectMapper objectMapper;

    private AvailabilityRequest validRequest;
    private List<AvailabilityDto> mockAvailabilityResponse;
    private List<SchedulingSuggestion> mockSuggestionsResponse;

    @BeforeEach
    void setUp() {
        ZonedDateTime startTime = ZonedDateTime.parse("2024-01-15T09:00:00Z");
        ZonedDateTime endTime = ZonedDateTime.parse("2024-01-15T17:00:00Z");

        validRequest = AvailabilityRequest.builder()
                .startTime(startTime)
                .endTime(endTime)
                .usernames(Arrays.asList("user1", "user2"))
                .durationMinutes(60)
                .build();

        // Mock availability response
        AvailabilityDto.TimeSlot busySlot = AvailabilityDto.TimeSlot.builder()
                .start(ZonedDateTime.parse("2024-01-15T10:00:00Z"))
                .end(ZonedDateTime.parse("2024-01-15T11:00:00Z"))
                .eventTitle("Meeting")
                .build();

        AvailabilityDto.TimeSlot availableSlot = AvailabilityDto.TimeSlot.builder()
                .start(ZonedDateTime.parse("2024-01-15T11:00:00Z"))
                .end(ZonedDateTime.parse("2024-01-15T12:00:00Z"))
                .build();

        AvailabilityDto availability = AvailabilityDto.builder()
                .username("user1")
                .timezone("UTC")
                .busySlots(Arrays.asList(busySlot))
                .availableSlots(Arrays.asList(availableSlot))
                .build();

        mockAvailabilityResponse = Arrays.asList(availability);

        // Mock suggestions response
        SchedulingSuggestion.UserAvailability userAvailability = SchedulingSuggestion.UserAvailability.builder()
                .username("user1")
                .timezone("UTC")
                .localTime("11:00 AM")
                .isAvailable(true)
                .build();

        SchedulingSuggestion suggestion = SchedulingSuggestion.builder()
                .suggestedStart(ZonedDateTime.parse("2024-01-15T11:00:00Z"))
                .suggestedEnd(ZonedDateTime.parse("2024-01-15T12:00:00Z"))
                .participants(Arrays.asList(userAvailability))
                .description("Best available time slot")
                .build();

        mockSuggestionsResponse = Arrays.asList(suggestion);
    }

    @Test
    @WithMockUser
    void checkAvailability_WithValidRequest_ShouldReturnAvailability() throws Exception {
        // Given
        when(availabilityService.getAvailability(any(AvailabilityRequest.class)))
                .thenReturn(mockAvailabilityResponse);

        // When & Then
        mockMvc.perform(post("/availability/check")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].username").value("user1"))
                .andExpect(jsonPath("$[0].timezone").value("UTC"))
                .andExpect(jsonPath("$[0].busySlots").isArray())
                .andExpect(jsonPath("$[0].busySlots[0].eventTitle").value("Meeting"))
                .andExpect(jsonPath("$[0].availableSlots").isArray());
    }

    @Test
    @WithMockUser
    void checkAvailability_WithEmptyResponse_ShouldReturnEmptyList() throws Exception {
        // Given
        when(availabilityService.getAvailability(any(AvailabilityRequest.class)))
                .thenReturn(Collections.emptyList());

        // When & Then
        mockMvc.perform(post("/availability/check")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    @WithMockUser
    void checkAvailability_WithInvalidRequest_ShouldReturnError() throws Exception {
        // Given
        when(availabilityService.getAvailability(any(AvailabilityRequest.class)))
                .thenThrow(new IllegalArgumentException("Invalid request parameters"));

        // When & Then
        mockMvc.perform(post("/availability/check")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser
    void checkAvailability_WithServiceException_ShouldReturnError() throws Exception {
        // Given
        when(availabilityService.getAvailability(any(AvailabilityRequest.class)))
                .thenThrow(new IllegalArgumentException("User not found"));

        // When & Then
        mockMvc.perform(post("/availability/check")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    void getSchedulingSuggestions_WithValidRequest_ShouldReturnSuggestions() throws Exception {
        // Given
        when(availabilityService.getSchedulingSuggestions(any(AvailabilityRequest.class)))
                .thenReturn(mockSuggestionsResponse);

        // When & Then
        mockMvc.perform(post("/availability/suggestions")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].description").value("Best available time slot"))
                .andExpect(jsonPath("$[0].participants").isArray())
                .andExpect(jsonPath("$[0].participants[0].username").value("user1"))
                .andExpect(jsonPath("$[0].participants[0].isAvailable").value(true));
    }

    @Test
    @WithMockUser
    void getSchedulingSuggestions_WithEmptyResponse_ShouldReturnEmptyList() throws Exception {
        // Given
        when(availabilityService.getSchedulingSuggestions(any(AvailabilityRequest.class)))
                .thenReturn(Collections.emptyList());

        // When & Then
        mockMvc.perform(post("/availability/suggestions")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    @WithMockUser
    void getSchedulingSuggestions_WithInvalidDuration_ShouldReturnBadRequest() throws Exception {
        // Given
        AvailabilityRequest requestWithoutDuration = validRequest.toBuilder()
                .durationMinutes(null)
                .build();

        when(availabilityService.getSchedulingSuggestions(any(AvailabilityRequest.class)))
                .thenThrow(new IllegalArgumentException("Duration in minutes is required for suggestions"));

        // When & Then
        mockMvc.perform(post("/availability/suggestions")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestWithoutDuration)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    void getSchedulingSuggestions_WithServiceException_ShouldReturnError() throws Exception {
        // Given
        when(availabilityService.getSchedulingSuggestions(any(AvailabilityRequest.class)))
                .thenThrow(new RuntimeException("Internal service error"));

        // When & Then
        mockMvc.perform(post("/availability/suggestions")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isInternalServerError());
    }


} 