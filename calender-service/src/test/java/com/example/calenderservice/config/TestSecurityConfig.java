package com.example.calenderservice.config;

import com.example.calenderservice.auth.UserDetailService;
import com.example.calenderservice.service.JwtService;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.crypto.password.PasswordEncoder; // Keep import for clarity, but remove bean

import static org.mockito.Mockito.mock;

@TestConfiguration
public class TestSecurityConfig {

    @Bean
    @Primary
    public UserDetailService userDetailService() {
        return mock(UserDetailService.class);
    }

    @Bean
    @Primary
    public JwtService jwtService() {
        return mock(JwtService.class);
    }

    @Bean
    @Primary
    public PasswordEncoder passwordEncoder() {
        return mock(PasswordEncoder.class);
    }
}