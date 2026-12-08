package com.example.demo.dto;

import java.time.Instant;

/**
 * Public-safe representation of the authenticated user's profile.
 * Never includes password or password hash fields.
 */
public record UserProfileResponse(
		String username,
		String firstName,
		String lastName,
		String email,
		Instant createdAt,
		boolean profileComplete) {
}
