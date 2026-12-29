package com.vcube.securedigitalvault.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import com.vcube.securedigitalvault.common.exception.EmailAlreadyExistsException;
import com.vcube.securedigitalvault.common.exception.UserNameAlreadyExistsException;

import com.vcube.securedigitalvault.user.dto.UserRegistrationRequest;
import com.vcube.securedigitalvault.user.dto.UserResponse;

import com.vcube.securedigitalvault.user.entity.User;
import com.vcube.securedigitalvault.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
public class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    private UserRegistrationRequest request;

    @BeforeEach
    void setUp() {

        request = new UserRegistrationRequest();

        request.setUsername("Chaitanya");
        request.setEmail("USER@example.com");
        request.setPassword("Password123");
    }

    @Test
    @DisplayName("Should register a user successfully")
    void shouldRegisterUser() {

        when(userRepository.existsByUsername("chaitanya"))
                .thenReturn(false);

        when(userRepository.existsByEmail("user@example.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("Password123"))
                .thenReturn("bcrypt-hash");

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> {

                    User savedUser = invocation.getArgument(0);

                    savedUser.setId(1L);

                    return savedUser;
                });

        UserResponse response = userService.registerUser(request);

        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getUsername()).isEqualTo("chaitanya");
        assertThat(response.getEmail()).isEqualTo("user@example.com");
        assertThat(response.getRole()).isNotNull();

        verify(passwordEncoder).encode("Password123");
        verify(userRepository).save(any(User.class));
    }

    @Test
    @DisplayName("Should reject an already existing username")
    void shouldRejectDuplicateUsername() {

        when(userRepository.existsByUsername("chaitanya"))
                .thenReturn(true);

        assertThrows(
                UserNameAlreadyExistsException.class,
                () -> userService.registerUser(request)
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should reject an already existing email")
    void shouldRejectDuplicateEmail() {

        when(userRepository.existsByUsername("chaitanya"))
                .thenReturn(false);

        when(userRepository.existsByEmail("user@example.com"))
                .thenReturn(true);

        assertThrows(
                EmailAlreadyExistsException.class,
                () -> userService.registerUser(request)
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should throw 404 when user does not exist")
    void shouldReturnNotFoundForUnknownUser() {

        when(userRepository.findById(999L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> userService.getUserById(999L)
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }
}