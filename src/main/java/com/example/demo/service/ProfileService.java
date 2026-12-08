package com.example.demo.service;

import com.example.demo.dto.UpdateProfileRequest;
import com.example.demo.dto.UserProfileResponse;

/**
 * Service contract for retrieving, updating, and deleting the authenticated user's profile.
 */
public interface ProfileService {

	/**
	 * Retrieves the profile for the currently authenticated username.
	 */
	UserProfileResponse getProfile(String authenticatedUsername);

	/**
	 * Updates the authenticated user's personal profile fields in Google Cloud Datastore.
	 */
	UserProfileResponse updateProfile(String authenticatedUsername, UpdateProfileRequest request);

	/**
	 * Verifies the user's current password and permanently deletes their account from Cloud Datastore.
	 */
	void deleteAccount(String authenticatedUsername, String rawPassword);
}
