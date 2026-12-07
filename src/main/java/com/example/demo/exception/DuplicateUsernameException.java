package com.example.demo.exception;

/**
 * Thrown when a user attempts to register with a username that already exists.
 */
public class DuplicateUsernameException extends RuntimeException {

	public DuplicateUsernameException(String message) {
		super(message);
	}
}
