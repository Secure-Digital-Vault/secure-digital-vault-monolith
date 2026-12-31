
package com.vcube.securedigitalvault.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.vcube.securedigitalvault.user.dto.UserRegistrationRequest;
import com.vcube.securedigitalvault.user.dto.UserResponse;
import com.vcube.securedigitalvault.user.dto.UserUpdateRequest;
import com.vcube.securedigitalvault.user.entity.User;
import com.vcube.securedigitalvault.user.repository.UserRepository;

import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final List<Long> createdUserIds = new ArrayList<>();

    /*
     * Current development HTTP Basic credentials from SecurityConfig.
     *
     * These are only for the existing development security setup.
     * Stage 2 will replace this arrangement with real authentication.
     */
    private static final String BASIC_AUTH_HEADER =
            "Basic " + Base64.getEncoder().encodeToString(
                    "vaultdev:VaultDev@123".getBytes(StandardCharsets.UTF_8));

    private UserRegistrationRequest createRegistrationRequest(
            String username, String email, String password) {

        UserRegistrationRequest request = new UserRegistrationRequest();
        request.setUsername(username);
        request.setEmail(email);
        request.setPassword(password);

        return request;
    }

    private UserResponse registerUser(UserRegistrationRequest request) throws Exception {

        MvcResult result = mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();

        UserResponse response = jsonMapper.readValue(
                result.getResponse().getContentAsString(),
                UserResponse.class);

        createdUserIds.add(response.getId());

        return response;
    }

    private String uniqueSuffix() {
        return UUID.randomUUID().toString()
                .replace("-", "")
                .substring(0, 12);
    }

    @Test
    @DisplayName("Should register a user, persist it and retrieve it successfully")
    void shouldRegisterAndRetrieveUser() throws Exception {

        String suffix = uniqueSuffix();

        String username = "IT_" + suffix.toUpperCase();
        String email = "IT-" + suffix.toUpperCase() + "@EXAMPLE.COM";
        String password = "StrongPass@123";

        UserRegistrationRequest request =
                createRegistrationRequest(username, email, password);

        UserResponse registeredUser = registerUser(request);

        // Verify registration response
        assertThat(registeredUser.getId()).isNotNull();
        assertThat(registeredUser.getUsername())
                .isEqualTo(username.toLowerCase());
        assertThat(registeredUser.getEmail())
                .isEqualTo(email.toLowerCase());
        assertThat(registeredUser.getCreatedAt()).isNotNull();

        // Verify the response does not expose the password
        mockMvc.perform(get("/api/users/{id}", registeredUser.getId())
                .header(HttpHeaders.AUTHORIZATION, BASIC_AUTH_HEADER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(registeredUser.getId()))
                .andExpect(jsonPath("$.username").value(username.toLowerCase()))
                .andExpect(jsonPath("$.email").value(email.toLowerCase()))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.password").doesNotExist());

        // Verify actual database persistence
        User savedUser = userRepository.findById(registeredUser.getId())
                .orElseThrow();

        assertThat(savedUser.getUsername()).isEqualTo(username.toLowerCase());
        assertThat(savedUser.getEmail()).isEqualTo(email.toLowerCase());
        assertThat(savedUser.getCreatedAt()).isNotNull();

        // Verify that the password is BCrypt-encoded
        assertThat(savedUser.getPassword()).isNotEqualTo(password);
        assertThat(passwordEncoder.matches(password, savedUser.getPassword()))
                .isTrue();
    }

    @Test
    @DisplayName("Should reject registration when the username already exists")
    void shouldRejectDuplicateUsername() throws Exception {

        String suffix = uniqueSuffix();
        String username = "user_" + suffix;

        registerUser(createRegistrationRequest(
                username,
                "first_" + suffix + "@example.com",
                "StrongPass@123"));

        UserRegistrationRequest duplicateRequest =
                createRegistrationRequest(
                        username,
                        "second_" + suffix + "@example.com",
                        "StrongPass@123");

        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(duplicateRequest)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("Should reject registration when the email already exists")
    void shouldRejectDuplicateEmail() throws Exception {

        String suffix = uniqueSuffix();
        String email = "user_" + suffix + "@example.com";

        registerUser(createRegistrationRequest(
                "first_" + suffix,
                email,
                "StrongPass@123"));

        UserRegistrationRequest duplicateRequest =
                createRegistrationRequest(
                        "second_" + suffix,
                        email,
                        "StrongPass@123");

        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(duplicateRequest)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("Should reject registration when the request contains invalid data")
    void shouldRejectInvalidRegistration() throws Exception {

        UserRegistrationRequest request =
                createRegistrationRequest(
                        "",
                        "invalid-email",
                        "123");

        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.validationErrors").exists());
    }

    @Test
    @DisplayName("Should update a user's profile and preserve the original creation timestamp")
    void shouldUpdateUserProfile() throws Exception {

        String suffix = uniqueSuffix();

        UserResponse originalUser = registerUser(
                createRegistrationRequest(
                        "original_" + suffix,
                        "original_" + suffix + "@example.com",
                        "StrongPass@123"));

        UserUpdateRequest updateRequest = new UserUpdateRequest();
        updateRequest.setUsername("updated_" + suffix);
        updateRequest.setEmail("updated_" + suffix + "@example.com");

        MvcResult result = mockMvc.perform(put("/api/users/{id}", originalUser.getId())
                .header(HttpHeaders.AUTHORIZATION, BASIC_AUTH_HEADER)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("updated_" + suffix))
                .andExpect(jsonPath("$.email").value("updated_" + suffix + "@example.com"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andReturn();

        UserResponse updatedResponse = jsonMapper.readValue(
                result.getResponse().getContentAsString(),
                UserResponse.class);

//        LocalDateTime equality compares nanoseconds exactly.
//        This commonly happens when the database stores timestamps at microsecond precision,
//        but the in-memory originalUser still has nanosecond precision.
        LocalDateTime persistedCreatedAt = userRepository.findById(originalUser.getId())
                .orElseThrow()
                .getCreatedAt();
        
        assertThat(updatedResponse.getCreatedAt())
                .isEqualTo(persistedCreatedAt);

        // Verify the updated information was persisted
        User updatedUser = userRepository.findById(originalUser.getId())
                .orElseThrow();

        assertThat(updatedUser.getUsername()).isEqualTo("updated_" + suffix);
        assertThat(updatedUser.getEmail()).isEqualTo("updated_" + suffix + "@example.com");
//        same LocalDateTime equality problem as above, thus the same solution
        assertThat(updatedUser.getCreatedAt()).isEqualTo(persistedCreatedAt);
    }

    @Test
    @DisplayName("Should return 404 when retrieving a user that does not exist")
    void shouldReturnNotFoundForNonExistingUser() throws Exception {

        mockMvc.perform(get("/api/users/{id}", Long.MAX_VALUE)
                .header(HttpHeaders.AUTHORIZATION, BASIC_AUTH_HEADER))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Should require authentication when retrieving a user")
    void shouldRequireAuthenticationForProtectedEndpoint() throws Exception {

        mockMvc.perform(get("/api/users/{id}", 1L))
                .andExpect(status().isUnauthorized());
    }

    @AfterEach
    void cleanUp() {
        if (!createdUserIds.isEmpty()) {
            userRepository.deleteAllById(createdUserIds);
            createdUserIds.clear();
        }
    }
}
