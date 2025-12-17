package com.example.calenderservice.auth;

import com.example.calenderservice.entity.User;
import com.example.calenderservice.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class UserDetailServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserDetailService userDetailService;

    private User user;

    @BeforeEach
    public void setUp() {
        user = new User();
        user.setId(1L);
        user.setUsername("testuser");
        user.setPassword("password");
        user.setEmail("test@test.com");
    }

    @Test
    public void testLoadUserByUsername() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(user));
        UserDetails userDetails = userDetailService.loadUserByUsername("testuser");
        assertEquals(user.getUsername(), userDetails.getUsername());
    }

    @Test
    public void testLoadUserByUsername_NotFound() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.empty());
        assertThrows(UsernameNotFoundException.class, () -> {
            userDetailService.loadUserByUsername("testuser");
        });
    }

    @Test
    public void testRegisterUser() {
        when(userRepository.existsByUsername("testuser")).thenReturn(false);
        when(userRepository.existsByEmail("test@test.com")).thenReturn(false);
        when(passwordEncoder.encode("password")).thenReturn("encodedPassword");
        when(userRepository.save(any(User.class))).thenReturn(user);

        User newUser = userDetailService.registerUser("testuser", "password", "test@test.com", "UTC");
        assertEquals(user.getUsername(), newUser.getUsername());
    }

    @Test
    public void testRegisterUser_UsernameExists() {
        when(userRepository.existsByUsername("testuser")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> {
            userDetailService.registerUser("testuser", "password", "test@test.com", "UTC");
        });
    }

    @Test
    public void testRegisterUser_EmailExists() {
        when(userRepository.existsByUsername("testuser")).thenReturn(false);
        when(userRepository.existsByEmail("test@test.com")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> {
            userDetailService.registerUser("testuser", "password", "test@test.com", "UTC");
        });
    }

    @Test
    public void testAuthenticateUser() {
        when(userRepository.findByUsernameOrEmail("testuser", "testuser")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password", user.getPassword())).thenReturn(true);
        User authenticatedUser = userDetailService.authenticateUser("testuser", "password");
        assertEquals(user.getUsername(), authenticatedUser.getUsername());
    }

    @Test
    public void testAuthenticateUser_InvalidCredentials() {
        when(userRepository.findByUsernameOrEmail("testuser", "testuser")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password", user.getPassword())).thenReturn(false);
        assertThrows(IllegalArgumentException.class, () -> {
            userDetailService.authenticateUser("testuser", "password");
        });
    }

    @Test
    public void testAuthenticateUser_UserNotFound() {
        when(userRepository.findByUsernameOrEmail("testuser", "testuser")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> {
            userDetailService.authenticateUser("testuser", "password");
        });
    }

    @Test
    public void testChangePassword() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("oldPassword", user.getPassword())).thenReturn(true);
        when(passwordEncoder.encode("newPassword")).thenReturn("newEncodedPassword");

        userDetailService.changePassword("testuser", "oldPassword", "newPassword");
        assertEquals("newEncodedPassword", user.getPassword());
    }

    @Test
    public void testChangePassword_InvalidOldPassword() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("oldPassword", user.getPassword())).thenReturn(false);
        assertThrows(IllegalArgumentException.class, () -> {
            userDetailService.changePassword("testuser", "oldPassword", "newPassword");
        });
    }

    @Test
    public void testChangePassword_UserNotFound() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> {
            userDetailService.changePassword("testuser", "oldPassword", "newPassword");
        });
    }

    @Test
    public void testFindById() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        Optional<User> foundUser = userDetailService.findById(1L);
        assertTrue(foundUser.isPresent());
        assertEquals(user.getId(), foundUser.get().getId());
    }
}