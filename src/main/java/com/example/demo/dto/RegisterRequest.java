package com.example.demo.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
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
		String email,

		@NotBlank(message = "Password is required")
		@Size(min = 6, max = 100, message = "Password must be between 6 and 100 characters")
		String password,

		@NotBlank(message = "Password confirmation is required")
		String confirmPassword) {

	public RegisterRequest {
		if (username != null) {
			username = username.trim();
		}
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

	@AssertTrue(message = "Passwords do not match")
	public boolean isConfirmPassword() {
		if (this.password == null || this.confirmPassword == null) {
			return true;
		}
		return this.password.equals(this.confirmPassword);
	}
}
