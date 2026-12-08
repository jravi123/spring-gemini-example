package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload requiring current password confirmation prior to account deletion.
 */
public record DeleteAccountRequest(
		@NotBlank(message = "Password confirmation is required")
		String password) {
}
