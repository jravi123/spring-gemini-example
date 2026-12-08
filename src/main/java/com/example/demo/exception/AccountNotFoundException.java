package com.example.demo.exception;

/**
 * Thrown when an authenticated user's account record cannot be found in Datastore.
 */
public class AccountNotFoundException extends RuntimeException {

	public AccountNotFoundException(String message) {
		super(message);
	}
}
