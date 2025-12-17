
package com.example.calender.auth.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class AuthModelTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    void testChangePasswordRequest() throws Exception {
        ChangePasswordRequest request = new ChangePasswordRequest();
        request.setOldPassword("old");
        request.setNewPassword("new");

        String json = objectMapper.writeValueAsString(request);
        ChangePasswordRequest deserializedRequest = objectMapper.readValue(json, ChangePasswordRequest.class);

        assertEquals(request.getOldPassword(), deserializedRequest.getOldPassword());
        assertEquals(request.getNewPassword(), deserializedRequest.getNewPassword());
    }

    @Test
    void testErrorResponse() throws Exception {
        ErrorResponse response = new ErrorResponse();
        response.setError("error");
        response.setDetails("details");

        String json = objectMapper.writeValueAsString(response);
        ErrorResponse deserializedResponse = objectMapper.readValue(json, ErrorResponse.class);

        assertEquals(response.getError(), deserializedResponse.getError());
        assertEquals(response.getDetails(), deserializedResponse.getDetails());
    }

    @Test
    void testLoginRequest() throws Exception {
        LoginRequest request = new LoginRequest();
        request.setUsername("user");
        request.setPassword("pass");

        String json = objectMapper.writeValueAsString(request);
        LoginRequest deserializedRequest = objectMapper.readValue(json, LoginRequest.class);

        assertEquals(request.getUsername(), deserializedRequest.getUsername());
        assertEquals(request.getPassword(), deserializedRequest.getPassword());
    }

    @Test
    void testLoginResponse() throws Exception {
        LoginResponse response = new LoginResponse();
        response.setToken("token");
        response.setExpiresAt(OffsetDateTime.now());

        String json = objectMapper.writeValueAsString(response);
        LoginResponse deserializedResponse = objectMapper.readValue(json, LoginResponse.class);

        assertEquals(response.getToken(), deserializedResponse.getToken());
    }

    @Test
    void testMessageResponse() throws Exception {
        MessageResponse response = new MessageResponse();
        response.setMessage("message");

        String json = objectMapper.writeValueAsString(response);
        MessageResponse deserializedResponse = objectMapper.readValue(json, MessageResponse.class);

        assertEquals(response.getMessage(), deserializedResponse.getMessage());
    }

    @Test
    void testUserRegistrationRequest() throws Exception {
        UserRegistrationRequest request = new UserRegistrationRequest();
        request.setUsername("user");
        request.setPassword("pass");
        request.setEmail("email");
        request.setTimezone("tz");

        String json = objectMapper.writeValueAsString(request);
        UserRegistrationRequest deserializedRequest = objectMapper.readValue(json, UserRegistrationRequest.class);

        assertEquals(request.getUsername(), deserializedRequest.getUsername());
        assertEquals(request.getPassword(), deserializedRequest.getPassword());
        assertEquals(request.getEmail(), deserializedRequest.getEmail());
        assertEquals(request.getTimezone(), deserializedRequest.getTimezone());
    }

    @Test
    void testUserResponse() throws Exception {
        UserResponse response = new UserResponse();
        response.setId(1L);
        response.setUsername("user");
        response.setEmail("email");
        response.setTimezone("tz");
        response.setCreatedAt(OffsetDateTime.now());

        String json = objectMapper.writeValueAsString(response);
        UserResponse deserializedResponse = objectMapper.readValue(json, UserResponse.class);

        assertEquals(response.getId(), deserializedResponse.getId());
        assertEquals(response.getUsername(), deserializedResponse.getUsername());
        assertEquals(response.getEmail(), deserializedResponse.getEmail());
        assertEquals(response.getTimezone(), deserializedResponse.getTimezone());
    }
}
