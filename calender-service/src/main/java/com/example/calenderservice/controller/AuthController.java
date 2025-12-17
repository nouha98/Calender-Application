package com.example.calenderservice.controller;

import java.time.OffsetDateTime;

import com.example.calender.auth.api.AuthApi;
import com.example.calender.auth.model.ChangePasswordRequest;
import com.example.calender.auth.model.ErrorResponse;
import com.example.calender.auth.model.LoginRequest;
import com.example.calender.auth.model.LoginResponse;
import com.example.calender.auth.model.MessageResponse;
import com.example.calender.auth.model.UserRegistrationRequest;
import com.example.calender.auth.model.UserResponse;
import com.example.calenderservice.auth.UserDetailService;
import com.example.calenderservice.entity.User;
import com.example.calenderservice.service.JwtService;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;

@RestController
@AllArgsConstructor
public class AuthController implements AuthApi {

    private final UserDetailService userDetailService;
    private final JwtService jwtService;

    @GetMapping("/auth/me")
    public ResponseEntity<UserResponse> getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof com.example.calenderservice.auth.SecurityUser) {
            com.example.calenderservice.auth.SecurityUser securityUser = (com.example.calenderservice.auth.SecurityUser) principal;
            User user = securityUser.getUser(); // Assumes SecurityUser has a getUser() method

            UserResponse response = new UserResponse();
            response.setId(user.getId());
            response.setUsername(user.getUsername());
            response.setEmail(user.getEmail());
            response.setTimezone(user.getTimezone());
            response.setCreatedAt(user.getCreatedAt());

            return ResponseEntity.ok(response);
        } else {
            // Handle cases where the principal is not the expected type, though this is unlikely
            // in a properly configured system.
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Register a new user
     */
    @Override
    public ResponseEntity<UserResponse> registerUser(UserRegistrationRequest userRegistrationRequest) {
        try {
            User user = userDetailService.registerUser(
                userRegistrationRequest.getUsername(),
                userRegistrationRequest.getPassword(),
                userRegistrationRequest.getEmail(),
                userRegistrationRequest.getTimezone()
            );

            UserResponse response = new UserResponse();
            response.setId(user.getId());
            response.setUsername(user.getUsername());
            response.setEmail(user.getEmail());
            response.setTimezone(user.getTimezone());
            response.setCreatedAt(user.getCreatedAt());

            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException(e.getMessage());
        }
    }

    /**
     * User login
     */
    @Override
    public ResponseEntity<LoginResponse> loginUser(LoginRequest loginRequest) {
        try {
            User user = userDetailService.authenticateUser(
                loginRequest.getUsername(),
                loginRequest.getPassword()
            );

            String token = jwtService.generateToken(user.getUsername());

            UserResponse userResponse = new UserResponse();
            userResponse.setId(user.getId());
            userResponse.setUsername(user.getUsername());
            userResponse.setEmail(user.getEmail());
            userResponse.setTimezone(user.getTimezone());
            userResponse.setCreatedAt(user.getCreatedAt());

            LoginResponse response = new LoginResponse();
            response.setToken(token);
            response.setUser(userResponse);
            response.setExpiresAt(OffsetDateTime.now().plus(java.time.Duration.ofMillis(jwtService.getJwtExpirationMs())));

            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            throw new AuthenticationException("Invalid credentials");
        }
    }

    /**
     * User logout
     */
    @Override
    public ResponseEntity<MessageResponse> logoutUser() {
        try {
            SecurityContextHolder.clearContext();

            MessageResponse response = new MessageResponse();
            response.setMessage("Logged out successfully");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            throw new RuntimeException("Logout failed");
        }
    }

    /**
     * Change password
     */
    @Override
    public ResponseEntity<MessageResponse> changePassword(ChangePasswordRequest changePasswordRequest) {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            String username = authentication.getName();

            userDetailService.changePassword(
                username,
                changePasswordRequest.getOldPassword(),
                changePasswordRequest.getNewPassword()
            );

            MessageResponse response = new MessageResponse();
            response.setMessage("Password changed successfully");
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException(e.getMessage());
        }
    }

    // Custom exceptions for proper error handling
    public static class AuthenticationException extends RuntimeException {
        public AuthenticationException(String message) {
            super(message);
        }
    }

    public static class BadRequestException extends RuntimeException {
        public BadRequestException(String message) {
            super(message);
        }
    }

    // Exception handler for authentication errors
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthenticationException(AuthenticationException e) {
        ErrorResponse errorResponse = new ErrorResponse();
        errorResponse.setError(e.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(errorResponse);
    }

    // Exception handler for bad request errors
    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ErrorResponse> handleBadRequestException(BadRequestException e) {
        ErrorResponse errorResponse = new ErrorResponse();
        errorResponse.setError(e.getMessage());
        return ResponseEntity.badRequest().body(errorResponse);
    }
} 