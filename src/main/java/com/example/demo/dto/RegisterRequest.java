package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request payload for registering a new BrewBuddy AI user account.
 */
public record RegisterRequest(
		@NotBlank(message = "Username is required")
		@Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
		@Pattern(regexp = "^\\S+$", message = "Username cannot contain spaces")
		String username,

		@NotBlank(message = "Password is required")
		@Size(min = 6, max = 100, message = "Password must be between 6 and 100 characters")
		String password) {

	public RegisterRequest {
		if (username != null) {
			username = username.trim();
		}
	}
}
