
package com.vcube.securedigitalvault.user.controller;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.vcube.securedigitalvault.user.dto.UserRegistrationRequest;
import com.vcube.securedigitalvault.user.dto.UserResponse;
import com.vcube.securedigitalvault.user.dto.UserUpdateRequest;
import com.vcube.securedigitalvault.user.entity.Role;
import com.vcube.securedigitalvault.user.service.UserService;

import tools.jackson.databind.json.JsonMapper;

@WebMvcTest(UserController.class)
@AutoConfigureMockMvc(addFilters = false)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @MockitoBean
    private UserService userService;

    private UserResponse createUserResponse() {
        UserResponse response = new UserResponse();
        response.setId(1L);
        response.setUsername("john_doe");
        response.setEmail("john@example.com");
        response.setRole(Role.USER);
        return response;
    }

    @Test
    @DisplayName("Should register a user and return 201 Created")
    void shouldRegisterUser() throws Exception {

        UserRegistrationRequest request = new UserRegistrationRequest();
        request.setUsername("john_doe");
        request.setEmail("john@example.com");
        request.setPassword("StrongPass123!");

        UserResponse response = createUserResponse();

        when(userService.registerUser(any(UserRegistrationRequest.class)))
                .thenReturn(response);

        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/users/1")))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.username").value("john_doe"))
                .andExpect(jsonPath("$.email").value("john@example.com"))
                .andExpect(jsonPath("$.role").value("USER"));

        verify(userService).registerUser(any(UserRegistrationRequest.class));
    }

    @Test
    @DisplayName("Should return 400 Bad Request when registration data is invalid")
    void shouldRejectInvalidRegistrationRequest() throws Exception {

        UserRegistrationRequest request = new UserRegistrationRequest();
        request.setUsername("");
        request.setEmail("invalid-email");
        request.setPassword("123");

        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
        
        verify(userService, org.mockito.Mockito.never())
        .registerUser(any(UserRegistrationRequest.class));
    }

    @Test
    @DisplayName("Should retrieve a user by ID and return 200 OK")
    void shouldGetUserById() throws Exception {

        UserResponse response = createUserResponse();

        when(userService.getUserById(1L)).thenReturn(response);

        mockMvc.perform(get("/api/users/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.username").value("john_doe"))
                .andExpect(jsonPath("$.email").value("john@example.com"))
                .andExpect(jsonPath("$.role").value("USER"));

        verify(userService).getUserById(1L);
    }

    @Test
    @DisplayName("Should update a user's profile and return 200 OK")
    void shouldUpdateUser() throws Exception {

        UserUpdateRequest request = new UserUpdateRequest();
        request.setUsername("john_updated");
        request.setEmail("john.updated@example.com");

        UserResponse response = createUserResponse();
        response.setUsername("john_updated");
        response.setEmail("john.updated@example.com");

        when(userService.updateUser(eq(1L), any(UserUpdateRequest.class)))
                .thenReturn(response);

        mockMvc.perform(put("/api/users/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.username").value("john_updated"))
                .andExpect(jsonPath("$.email").value("john.updated@example.com"));

        verify(userService).updateUser(eq(1L), any(UserUpdateRequest.class));
    }

    @Test
    @DisplayName("Should return 400 Bad Request when update data is invalid")
    void shouldRejectInvalidUpdateRequest() throws Exception {

        UserUpdateRequest request = new UserUpdateRequest();
        request.setUsername("");
        request.setEmail("invalid-email");

        mockMvc.perform(put("/api/users/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
        
        verify(userService, org.mockito.Mockito.never())
        .updateUser(eq(1L), any(UserUpdateRequest.class));
    }
}
