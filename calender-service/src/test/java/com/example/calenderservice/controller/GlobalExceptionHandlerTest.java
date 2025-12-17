
package com.example.calenderservice.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.dao.DataAccessResourceFailureException;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handleIllegalArgument_ShouldReturnBadRequest() {
        IllegalArgumentException ex = new IllegalArgumentException("Test");
        ResponseEntity<String> response = handler.handleIllegalArgument(ex);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Bad request: Test", response.getBody());
    }

    @Test
    void handleAccessDenied_ShouldReturnForbidden() {
        AccessDeniedException ex = new AccessDeniedException("Test");
        ResponseEntity<String> response = handler.handleAccessDenied(ex);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals("Access denied: Test", response.getBody());
    }

    @Test
    void handleDatabaseErrors_ShouldReturnServiceUnavailable() {
        DataAccessResourceFailureException ex = new DataAccessResourceFailureException("Test");
        ResponseEntity<String> response = handler.handleDatabaseErrors(ex);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals("Database error: Test", response.getBody());
    }

    @Test
    void handleGeneric_ShouldReturnInternalServerError() {
        Exception ex = new Exception("Test");
        ResponseEntity<String> response = handler.handleGeneric(ex);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals("Server error: Test", response.getBody());
    }
}
