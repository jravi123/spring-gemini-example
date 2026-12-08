package com.example.demo.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request payload for updating the authenticated user's personal profile details.
 */
public record UpdateProfileRequest(
		@NotBlank(message = "First name is required")
		@Size(max = 100, message = "First name must not exceed 100 characters")
		String firstName,

		@NotBlank(message = "Last name is required")
		@Size(max = 100, message = "Last name must not exceed 100 characters")
		String lastName,

		@NotBlank(message = "Email address is required")
		@Email(message = "Please enter a valid email address")
		@Pattern(regexp = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$", message = "Please enter a valid email address")
		@Size(max = 254, message = "Email address must not exceed 254 characters")
		String email) {

	public UpdateProfileRequest {
		if (firstName != null) {
			firstName = firstName.trim();
		}
		if (lastName != null) {
			lastName = lastName.trim();
		}
		if (email != null) {
			email = email.trim();
		}
	}
}
