
package com.example.calender.auth.model;

import org.junit.jupiter.api.Test;
import java.time.OffsetDateTime;
import static org.junit.jupiter.api.Assertions.*;

public class GeneratedAuthModelTest {

    @Test
    void testChangePasswordRequest() {
        ChangePasswordRequest request1 = new ChangePasswordRequest();
        request1.setOldPassword("old");
        request1.setNewPassword("new");

        ChangePasswordRequest request2 = new ChangePasswordRequest();
        request2.setOldPassword("old");
        request2.setNewPassword("new");

        assertEquals(request1, request2);
        assertEquals(request1.hashCode(), request2.hashCode());
        assertNotNull(request1.toString());
    }

    @Test
    void testErrorResponse() {
        ErrorResponse response1 = new ErrorResponse();
        response1.setError("error");
        response1.setDetails("details");

        ErrorResponse response2 = new ErrorResponse();
        response2.setError("error");
        response2.setDetails("details");

        assertEquals(response1, response2);
        assertEquals(response1.hashCode(), response2.hashCode());
        assertNotNull(response1.toString());
    }

    @Test
    void testLoginRequest() {
        LoginRequest request1 = new LoginRequest();
        request1.setUsername("user");
        request1.setPassword("pass");

        LoginRequest request2 = new LoginRequest();
        request2.setUsername("user");
        request2.setPassword("pass");

        assertEquals(request1, request2);
        assertEquals(request1.hashCode(), request2.hashCode());
        assertNotNull(request1.toString());
    }

    @Test
    void testLoginResponse() {
        LoginResponse response1 = new LoginResponse();
        response1.setToken("token");
        response1.setExpiresAt(OffsetDateTime.now());

        LoginResponse response2 = new LoginResponse();
        response2.setToken("token");
        response2.setExpiresAt(response1.getExpiresAt());

        assertEquals(response1, response2);
        assertEquals(response1.hashCode(), response2.hashCode());
        assertNotNull(response1.toString());
    }

    @Test
    void testMessageResponse() {
        MessageResponse response1 = new MessageResponse();
        response1.setMessage("message");

        MessageResponse response2 = new MessageResponse();
        response2.setMessage("message");

        assertEquals(response1, response2);
        assertEquals(response1.hashCode(), response2.hashCode());
        assertNotNull(response1.toString());
    }

    @Test
    void testUserRegistrationRequest() {
        UserRegistrationRequest request1 = new UserRegistrationRequest();
        request1.setUsername("user");
        request1.setPassword("pass");
        request1.setEmail("email");
        request1.setTimezone("tz");

        UserRegistrationRequest request2 = new UserRegistrationRequest();
        request2.setUsername("user");
        request2.setPassword("pass");
        request2.setEmail("email");
        request2.setTimezone("tz");

        assertEquals(request1, request2);
        assertEquals(request1.hashCode(), request2.hashCode());
        assertNotNull(request1.toString());
    }

    @Test
    void testUserResponse() {
        UserResponse response1 = new UserResponse();
        response1.setId(1L);
        response1.setUsername("user");
        response1.setEmail("email");
        response1.setTimezone("tz");
        response1.setCreatedAt(OffsetDateTime.now());

        UserResponse response2 = new UserResponse();
        response2.setId(1L);
        response2.setUsername("user");
        response2.setEmail("email");
        response2.setTimezone("tz");
        response2.setCreatedAt(response1.getCreatedAt());

        assertEquals(response1, response2);
        assertEquals(response1.hashCode(), response2.hashCode());
        assertNotNull(response1.toString());
    }
}
