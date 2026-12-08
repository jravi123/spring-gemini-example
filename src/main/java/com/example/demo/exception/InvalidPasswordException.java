package com.example.demo.exception;

/**
 * Thrown when a sensitive account operation receives an incorrect password confirmation.
 */
public class InvalidPasswordException extends RuntimeException {

	public InvalidPasswordException(String message) {
		super(message);
	}
}
