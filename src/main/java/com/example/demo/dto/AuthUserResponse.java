package com.example.demo.dto;

/**
 * Public-safe user response returned after registration or session inspection.
 */
public record AuthUserResponse(
		String username,
		String message) {
}
