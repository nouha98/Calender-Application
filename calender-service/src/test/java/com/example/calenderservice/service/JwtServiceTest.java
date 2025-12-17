package com.example.calenderservice.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

public class JwtServiceTest {

    private JwtService jwtService;

    @BeforeEach
    public void setUp() {
        jwtService = new JwtService();
        jwtService.setJwtSecret("======================Secret-Key======================");
        jwtService.setJwtExpirationMs(60000);
        jwtService.init();
    }

    @Test
    public void testGenerateToken() {
        String username = "testuser";
        String token = jwtService.generateToken(username);
        assertNotNull(token);
    }

    @Test
    public void testGetUsernameFromToken() {
        String username = "testuser";
        String token = jwtService.generateToken(username);
        String extractedUsername = jwtService.getUsernameFromToken(token);
        assertEquals(username, extractedUsername);
    }

    @Test
    public void testValidateJwtToken() {
        String username = "testuser";
        String token = jwtService.generateToken(username);
        assertTrue(jwtService.validateJwtToken(token));
    }

    @Test
    public void testValidateJwtToken_InvalidToken() {
        String invalidToken = "invalid-token";
        assertFalse(jwtService.validateJwtToken(invalidToken));
    }

    @Test
    public void testValidateJwtToken_InvalidSignature() {
        String username = "testuser";
        String token = jwtService.generateToken(username);

        // Tamper with the token to invalidate the signature
        String tamperedToken = token.substring(0, token.lastIndexOf('.')) + ".invalidSignature";
        assertFalse(jwtService.validateJwtToken(tamperedToken));
    }

    @Test
    public void testValidateJwtToken_MalformedToken() {
        // A token that is not a valid JWS
        String malformedToken = "this.is.not.a.jwt";
        assertFalse(jwtService.validateJwtToken(malformedToken));
    }

    @Test
    public void testValidateJwtToken_UnsupportedToken() {
        // Create a token with a different algorithm (e.g., RS256)
        SecretKey rsaKey = Keys.secretKeyFor(SignatureAlgorithm.HS512); // Use a different key for signing
        String unsupportedToken = Jwts.builder()
                .subject("testuser")
                .signWith(rsaKey)
                .compact();

        assertFalse(jwtService.validateJwtToken(unsupportedToken));
    }

    @Test
    public void testValidateJwtToken_EmptyClaims() {
        String tokenWithEmptyClaims = Jwts.builder().compact();
        assertFalse(jwtService.validateJwtToken(tokenWithEmptyClaims));
    }

    @Test
    public void testValidateJwtToken_ExpiredToken() throws InterruptedException {
        jwtService.setJwtExpirationMs(1);
        jwtService.init();
        String username = "testuser";
        String token = jwtService.generateToken(username);
        Thread.sleep(10);
        assertFalse(jwtService.validateJwtToken(token));
    }
} 