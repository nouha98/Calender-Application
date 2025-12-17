package com.example.calenderservice.controller;

import com.example.calender.auth.model.ChangePasswordRequest;
import com.example.calender.auth.model.LoginRequest;
import com.example.calender.auth.model.UserRegistrationRequest;
import com.example.calenderservice.auth.SecurityUser;
import com.example.calenderservice.entity.User;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.ActiveProfiles;

import java.time.OffsetDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser
@ActiveProfiles("test")
public class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void getCurrentUser_ShouldReturnUserResponse() throws Exception {
        User user = new User();
        user.setId(1L);
        user.setUsername("testuser");
        user.setEmail("test@example.com");
        user.setTimezone("UTC");
        user.setCreatedAt(OffsetDateTime.now());

        SecurityUser securityUser = new SecurityUser(user);

        mockMvc.perform(get("/auth/me")
                .with(SecurityMockMvcRequestPostProcessors.user(securityUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1L))
                .andExpect(jsonPath("$.username").value("testuser"))
                .andExpect(jsonPath("$.email").value("test@example.com"))
                .andExpect(jsonPath("$.timezone").value("UTC"));
    }

    @Test
    void registerUser_ShouldReturnUserResponse() throws Exception {
        UserRegistrationRequest request = new UserRegistrationRequest();
        request.setUsername("newuser");
        request.setPassword("password");
        request.setEmail("newuser@example.com");
        request.setTimezone("America/New_York");

        mockMvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.username").value("newuser"))
                .andExpect(jsonPath("$.email").value("newuser@example.com"))
                .andExpect(jsonPath("$.timezone").value("America/New_York"))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    @Test
    void loginUser_ShouldReturnLoginResponse() throws Exception {
        UserRegistrationRequest registerRequest = new UserRegistrationRequest();
        registerRequest.setUsername("testuser");
        registerRequest.setPassword("password");
        registerRequest.setEmail("testuser@example.com");
        registerRequest.setTimezone("UTC");

        mockMvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(registerRequest)));

        LoginRequest request = new LoginRequest();
        request.setUsername("testuser");
        request.setPassword("password");

        mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists())
                .andExpect(jsonPath("$.user.id").exists())
                .andExpect(jsonPath("$.user.username").value("testuser"))
                .andExpect(jsonPath("$.user.email").value("testuser@example.com"))
                .andExpect(jsonPath("$.user.timezone").value("UTC"))
                .andExpect(jsonPath("$.expiresAt").exists());
    }

    @Test
    void logoutUser_ShouldReturnMessageResponse() throws Exception {
        mockMvc.perform(post("/auth/logout")
                .with(SecurityMockMvcRequestPostProcessors.csrf())
                .with(SecurityMockMvcRequestPostProcessors.user("testuser")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Logged out successfully"));
    }

    @Test
    void changePassword_ShouldReturnMessageResponse() throws Exception {
        UserRegistrationRequest registerRequest = new UserRegistrationRequest();
        registerRequest.setUsername("changeuser");
        registerRequest.setPassword("oldpassword");
        registerRequest.setEmail("changeuser@example.com");
        registerRequest.setTimezone("UTC");

        mockMvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(registerRequest)));

        ChangePasswordRequest request = new ChangePasswordRequest();
        request.setOldPassword("oldpassword");
        request.setNewPassword("newpassword");

        mockMvc.perform(put("/auth/change-password")
                .with(SecurityMockMvcRequestPostProcessors.csrf())
                .with(SecurityMockMvcRequestPostProcessors.user("changeuser"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password changed successfully"));
    }

    @Test
    void loginUser_WithInvalidCredentials_ShouldReturnUnauthorized() throws Exception {
        // Register a user first
        UserRegistrationRequest registerRequest = new UserRegistrationRequest();
        registerRequest.setUsername("testuser");
        registerRequest.setPassword("correctpassword");
        registerRequest.setEmail("testuser@example.com");
        registerRequest.setTimezone("UTC");

        mockMvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(registerRequest)));

        // Try to login with wrong password
        LoginRequest request = new LoginRequest();
        request.setUsername("testuser");
        request.setPassword("wrongpassword");

        mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registerUser_WithInvalidData_ShouldReturnBadRequest() throws Exception {
        UserRegistrationRequest request = new UserRegistrationRequest();
        request.setUsername(""); // Invalid empty username
        request.setPassword("password");
        request.setEmail("invalid-email"); // Invalid email format
        request.setTimezone("UTC");

        mockMvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registerUser_WithDuplicateUsername_ShouldReturnBadRequest() throws Exception {
        // Register first user
        UserRegistrationRequest firstRequest = new UserRegistrationRequest();
        firstRequest.setUsername("duplicateuser");
        firstRequest.setPassword("password");
        firstRequest.setEmail("first@example.com");
        firstRequest.setTimezone("UTC");

        mockMvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(firstRequest)))
                .andExpect(status().isCreated());

        // Try to register second user with same username
        UserRegistrationRequest secondRequest = new UserRegistrationRequest();
        secondRequest.setUsername("duplicateuser"); // Same username
        secondRequest.setPassword("password");
        secondRequest.setEmail("second@example.com");
        secondRequest.setTimezone("UTC");

        mockMvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(secondRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void changePassword_WithInvalidOldPassword_ShouldReturnBadRequest() throws Exception {
        // Register a user
        UserRegistrationRequest registerRequest = new UserRegistrationRequest();
        registerRequest.setUsername("passworduser");
        registerRequest.setPassword("correctpassword");
        registerRequest.setEmail("passworduser@example.com");
        registerRequest.setTimezone("UTC");

        mockMvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(registerRequest)));

        // Try to change password with wrong old password
        ChangePasswordRequest request = new ChangePasswordRequest();
        request.setOldPassword("wrongoldpassword");
        request.setNewPassword("newpassword");

        mockMvc.perform(put("/auth/change-password")
                .with(SecurityMockMvcRequestPostProcessors.csrf())
                .with(SecurityMockMvcRequestPostProcessors.user("passworduser"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }


}