package com.example.demo;

import java.time.Instant;

import org.springframework.data.annotation.Id;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.google.cloud.spring.data.datastore.core.mapping.Entity;

/**
 * Persistent user account entity stored in Google Cloud Datastore for BrewBuddy AI authentication.
 */
@Entity(name = "UserAccount")
public class UserAccount {

	@Id
	private String id;

	private String username;

	@JsonIgnore
	private String passwordHash;

	private String role;

	private String firstName;

	private String lastName;

	private String email;

	private Instant createdAt;

	public UserAccount() {
	}

	public UserAccount(String id, String username, String passwordHash, String role, Instant createdAt) {
		this(id, username, passwordHash, role, null, null, null, createdAt);
	}

	public UserAccount(
			String id,
			String username,
			String passwordHash,
			String role,
			String firstName,
			String lastName,
			String email,
			Instant createdAt) {
		this.id = id;
		this.username = username;
		this.passwordHash = passwordHash;
		this.role = role;
		this.firstName = firstName;
		this.lastName = lastName;
		this.email = email;
		this.createdAt = createdAt;
	}

	public String getId() {
		return this.id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getUsername() {
		return this.username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getPasswordHash() {
		return this.passwordHash;
	}

	public void setPasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	public String getRole() {
		return this.role;
	}

	public void setRole(String role) {
		this.role = role;
	}

	public String getFirstName() {
		return this.firstName;
	}

	public void setFirstName(String firstName) {
		this.firstName = firstName;
	}

	public String getLastName() {
		return this.lastName;
	}

	public void setLastName(String lastName) {
		this.lastName = lastName;
	}

	public String getEmail() {
		return this.email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public Instant getCreatedAt() {
		return this.createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}
}
