package com.example.demo.service;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.example.demo.UserAccount;
import com.example.demo.UserAccountRepository;
import com.example.demo.dto.RegisterRequest;
import com.example.demo.exception.DuplicateUsernameException;

/**
 * Handles BrewBuddy AI user registration and Spring Security authentication lookup
 * backed by Google Cloud Datastore and BCrypt password hashing.
 */
@Service
public class AuthService implements UserDetailsService {

	private static final Logger logger = LoggerFactory.getLogger(AuthService.class);
	private static final String DEFAULT_ROLE = "ROLE_USER";

	private final UserAccountRepository userAccountRepository;
	private final PasswordEncoder passwordEncoder;

	public AuthService(UserAccountRepository userAccountRepository, PasswordEncoder passwordEncoder) {
		this.userAccountRepository = userAccountRepository;
		this.passwordEncoder = passwordEncoder;
	}

	/**
	 * Registers a new user with a BCrypt-hashed password in Google Cloud Datastore.
	 *
	 * @throws DuplicateUsernameException if an account with the same username already exists
	 */
	public UserAccount registerUser(RegisterRequest request) {
		if (!StringUtils.hasText(request.password()) || !request.password().equals(request.confirmPassword())) {
			throw new IllegalArgumentException("Passwords do not match.");
		}

		String trimmedUsername = request.username().trim();
		String normalizedId = normalizeUsername(trimmedUsername);

		if (this.userAccountRepository.existsById(normalizedId)) {
			logger.info("Registration rejected: duplicate username '{}'", trimmedUsername);
			throw new DuplicateUsernameException(
					"Username '" + trimmedUsername + "' is already taken. Please choose another username.");
		}

		String passwordHash = this.passwordEncoder.encode(request.password());
		UserAccount account = new UserAccount(
				normalizedId,
				trimmedUsername,
				passwordHash,
				DEFAULT_ROLE,
				request.firstName().trim(),
				request.lastName().trim(),
				request.email().trim(),
				Instant.now());

		UserAccount saved = this.userAccountRepository.save(account);
		logger.info("Registered new user account '{}'", saved.getUsername());
		return saved;
	}

	@Override
	public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
		if (!StringUtils.hasText(username)) {
			throw new UsernameNotFoundException("Username cannot be blank.");
		}

		String normalizedId = normalizeUsername(username);
		UserAccount account = this.userAccountRepository.findById(normalizedId)
				.orElseThrow(() -> new UsernameNotFoundException("Invalid username or password."));

		String role = StringUtils.hasText(account.getRole()) ? account.getRole() : DEFAULT_ROLE;
		return User.builder()
				.username(account.getUsername())
				.password(account.getPasswordHash())
				.authorities(List.of(new SimpleGrantedAuthority(role)))
				.build();
	}

	public static String normalizeUsername(String username) {
		return username.trim().toLowerCase(Locale.ROOT);
	}
}
