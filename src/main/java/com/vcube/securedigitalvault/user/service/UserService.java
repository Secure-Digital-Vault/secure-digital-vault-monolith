package com.vcube.securedigitalvault.user.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.vcube.securedigitalvault.common.exception.EmailAlreadyExistsException;
import com.vcube.securedigitalvault.common.exception.UserNameAlreadyExistsException;
import com.vcube.securedigitalvault.user.dto.UserRegistrationRequest;
import com.vcube.securedigitalvault.user.dto.UserResponse;
import com.vcube.securedigitalvault.user.dto.UserUpdateRequest;
import com.vcube.securedigitalvault.user.entity.Role;
import com.vcube.securedigitalvault.user.entity.User;
import com.vcube.securedigitalvault.user.repository.UserRepository;

@Service
public class UserService {
	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;

	public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
	}

	private String normalizeUsername(String username) {
		return username.trim().toLowerCase(Locale.ROOT);
	}

	private String normalizeEmail(String email) {
		return email.trim().toLowerCase(Locale.ROOT);
	}

	public UserResponse registerUser(UserRegistrationRequest request) {
		String username = normalizeUsername(request.getUsername());
		String email = normalizeEmail(request.getEmail());

		// Check if username already exists
		if (userRepository.existsByUsername(username)) {
			throw new UserNameAlreadyExistsException("Username already exists: " + username);
		}

		// Check if email already exists
		if (userRepository.existsByEmail(email)) {
			throw new EmailAlreadyExistsException("Email already exists: " + email);
		}

		if (request.getPassword().getBytes(StandardCharsets.UTF_8).length > 72) {

			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Password must not exceed 72 UTF-8 bytes when BCrypt is used");
		}

		// BCryptPasswordEncoder.encode() returns a String (BCrypt hash format)
		String passwordHash = passwordEncoder.encode(request.getPassword());

		User user = new User();
		user.setUsername(username);
		user.setEmail(email);
		user.setPassword(passwordHash);
		user.setRole(Role.USER);

		userRepository.save(user);

		return mapToResponse(user);
	}

	public UserResponse getUserById(Long id) {
		User user = userRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with id: " + id));

		return mapToResponse(user);
	}

	@Transactional
	public UserResponse updateUser(Long id, UserUpdateRequest request) {
//		find the existing user
		User user = userRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with id: " + id));

//		Normalize incoming values
		String username = normalizeUsername(request.getUsername());
		String email = normalizeEmail(request.getEmail());

		// Check username only if it has changed
		if (!username.equals(user.getUsername()) && userRepository.existsByUsernameAndIdNot(username, id)) {

			throw new UserNameAlreadyExistsException("Username already exists: " + username);
		}

		// Check email only if it has changed
		if (!email.equals(user.getEmail()) && userRepository.existsByEmailAndIdNot(email, id)) {

			throw new EmailAlreadyExistsException("Email already exists: " + email);
		}

//		update editable fields
		user.setUsername(username);
		user.setEmail(email);

//		save updated user
		userRepository.save(user);
//		Since user was loaded inside a @Transactional method, it is typically a managed JPA entity.
//		If the values are identical, JPA usually detects no changed fields and may not issue an UPDATE statement

		return mapToResponse(user);
	}

//	DTO Mapping
//	It is an internal helper method, so there is no reason to expose it publicly. Thus, it is defined private
//	This process is later done with the help of MapStruct & ModelMapper
	private UserResponse mapToResponse(User user) {
		UserResponse response = new UserResponse();

		response.setId(user.getId());
		response.setUsername(user.getUsername());
		response.setEmail(user.getEmail());
		response.setRole(user.getRole());
		response.setCreatedAt(user.getCreatedAt());

		return response;
	}

}
