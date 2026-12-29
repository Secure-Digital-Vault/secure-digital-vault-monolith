package com.vcube.securedigitalvault.user.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import com.vcube.securedigitalvault.user.entity.Role;
import com.vcube.securedigitalvault.user.entity.User;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    // Helper method to create and save a user
    private User createAndSaveUser(String username, String email) {

        User user = new User();

        user.setUsername(username);
        user.setEmail(email);
        user.setPassword("test-password-hash");
        user.setRole(Role.USER);
        user.setEnabled(true);

        return userRepository.saveAndFlush(user);
    }

    // 1. Find user by username
    @Test
    @DisplayName("should find user by their username")
    void shouldFindUserByUsername() {

        User savedUser = createAndSaveUser(
                "chaitanya",
                "chaitanya@example.com"
        );

        var result = userRepository.findByUsername("chaitanya");

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(savedUser.getId());
        assertThat(result.get().getEmail())
                .isEqualTo("chaitanya@example.com");
    }

    // 2. Find user by email
    @Test
    @DisplayName("should find user by their email")
    void shouldFindUserByEmail() {

        User savedUser = createAndSaveUser(
                "chaitanya",
                "chaitanya@example.com"
        );

        var result = userRepository.findByEmail(
                "chaitanya@example.com"
        );

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(savedUser.getId());
        assertThat(result.get().getUsername()).isEqualTo("chaitanya");
    }

    // 3. Check whether username and email exist
    @Test
    @DisplayName("should check whether an username and email already exist")
    void shouldCheckWhetherUsernameAndEmailExist() {

        createAndSaveUser(
                "chaitanya",
                "chaitanya@example.com"
        );

        assertThat(userRepository.existsByUsername("chaitanya"))
                .isTrue();

        assertThat(userRepository.existsByUsername("unknown"))
                .isFalse();

        assertThat(userRepository.existsByEmail("chaitanya@example.com"))
                .isTrue();

        assertThat(userRepository.existsByEmail("unknown@example.com"))
                .isFalse();
    }

    // 4. Check username existence while excluding a particular user ID
    @Test
    @DisplayName("should check username existence while excluding a particular user ID")
    void shouldCheckUsernameExistenceExcludingUserId() {

        User firstUser = createAndSaveUser(
                "chaitanya",
                "chaitanya@example.com"
        );

        User secondUser = createAndSaveUser(
                "krishna",
                "krishna@example.com"
        );

        assertThat(
                userRepository.existsByUsernameAndIdNot(
                        "chaitanya",
                        secondUser.getId()
                )
        ).isTrue();

        assertThat(
                userRepository.existsByUsernameAndIdNot(
                        "chaitanya",
                        firstUser.getId()
                )
        ).isFalse();
    }

    // 5. Check email existence while excluding a particular user ID
    @Test
    @DisplayName("should check email existence while excluding a particular user ID")
    void shouldCheckEmailExistenceExcludingUserId() {

        User firstUser = createAndSaveUser(
                "chaitanya",
                "chaitanya@example.com"
        );

        User secondUser = createAndSaveUser(
                "krishna",
                "krishna@example.com"
        );

        assertThat(
                userRepository.existsByEmailAndIdNot(
                        "chaitanya@example.com",
                        secondUser.getId()
                )
        ).isTrue();

        assertThat(
                userRepository.existsByEmailAndIdNot(
                        "chaitanya@example.com",
                        firstUser.getId()
                )
        ).isFalse();
    }

    // 6. Verify database uniqueness constraint on username
    @Test
    @DisplayName("should verify database uniqueness constraint on username")
    void shouldRejectDuplicateUsername() {

        createAndSaveUser(
                "chaitanya",
                "chaitanya@example.com"
        );

        assertThatThrownBy(() ->
                createAndSaveUser(
                        "chaitanya",
                        "another@example.com"
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    // 7. Verify database uniqueness constraint on email
    @Test
    @DisplayName("should verify database uniqueness constraint on email")
    void shouldRejectDuplicateEmail() {

        createAndSaveUser(
                "chaitanya",
                "chaitanya@example.com"
        );

        assertThatThrownBy(() ->
                createAndSaveUser(
                        "anotheruser",
                        "chaitanya@example.com"
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    // 8. Verify entity lifecycle callbacks populate timestamps
    @Test
    @DisplayName("should verify entity lifecycle callbacks populate timestamps")
    void shouldPopulateAuditTimestampsWhenUserIsCreated() {

        User savedUser = createAndSaveUser(
                "chaitanya",
                "chaitanya@example.com"
        );

        assertThat(savedUser.getCreatedAt()).isNotNull();
        assertThat(savedUser.getUpdatedAt()).isNotNull();

        assertThat(savedUser.getCreatedAt())
                .isEqualTo(savedUser.getUpdatedAt());
    }
}