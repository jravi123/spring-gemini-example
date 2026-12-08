package com.example.demo.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.example.demo.UserAccount;
import com.example.demo.UserAccountRepository;
import com.example.demo.dto.UpdateProfileRequest;
import com.example.demo.dto.UserProfileResponse;
import com.example.demo.exception.AccountNotFoundException;
import com.example.demo.exception.InvalidPasswordException;

/**
 * Manages retrieval, updates, and verified deletion of authenticated BrewBuddy AI user profiles
 * stored in Google Cloud Datastore.
 */
@Service
public class DatastoreProfileService implements ProfileService {

	private static final Logger logger = LoggerFactory.getLogger(DatastoreProfileService.class);

	private final UserAccountRepository userAccountRepository;
	private final PasswordEncoder passwordEncoder;

	public DatastoreProfileService(UserAccountRepository userAccountRepository, PasswordEncoder passwordEncoder) {
		this.userAccountRepository = userAccountRepository;
		this.passwordEncoder = passwordEncoder;
	}

	@Override
	public UserProfileResponse getProfile(String authenticatedUsername) {
		UserAccount account = findAccountOrThrow(authenticatedUsername);
		return toProfileResponse(account);
	}

	@Override
	public UserProfileResponse updateProfile(String authenticatedUsername, UpdateProfileRequest request) {
		UserAccount account = findAccountOrThrow(authenticatedUsername);
		account.setFirstName(request.firstName().trim());
		account.setLastName(request.lastName().trim());
		account.setEmail(request.email().trim());

		UserAccount saved = this.userAccountRepository.save(account);
		logger.info("Updated profile for user '{}'", saved.getUsername());
		return toProfileResponse(saved);
	}

	@Override
	public void deleteAccount(String authenticatedUsername, String rawPassword) {
		UserAccount account = findAccountOrThrow(authenticatedUsername);

		if (!StringUtils.hasText(rawPassword)
				|| !StringUtils.hasText(account.getPasswordHash())
				|| !this.passwordEncoder.matches(rawPassword, account.getPasswordHash())) {
			logger.warn("Account deletion rejected for '{}': invalid password confirmation", account.getUsername());
			throw new InvalidPasswordException("Incorrect password. Account deletion cancelled.");
		}

		this.userAccountRepository.deleteById(account.getId());
		logger.info("Permanently deleted account for user '{}'", account.getUsername());
	}

	private UserAccount findAccountOrThrow(String authenticatedUsername) {
		if (!StringUtils.hasText(authenticatedUsername)) {
			throw new AccountNotFoundException("Authenticated user account was not found.");
		}
		String normalizedId = AuthService.normalizeUsername(authenticatedUsername);
		return this.userAccountRepository.findById(normalizedId)
				.orElseThrow(() -> new AccountNotFoundException("User account could not be found."));
	}

	private static UserProfileResponse toProfileResponse(UserAccount account) {
		boolean complete = StringUtils.hasText(account.getFirstName())
				&& StringUtils.hasText(account.getLastName())
				&& StringUtils.hasText(account.getEmail());

		return new UserProfileResponse(
				account.getUsername(),
				account.getFirstName(),
				account.getLastName(),
				account.getEmail(),
				account.getCreatedAt(),
				complete);
	}
}
