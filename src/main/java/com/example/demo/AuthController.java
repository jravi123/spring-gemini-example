package com.example.demo;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.dto.AuthUserResponse;
import com.example.demo.dto.RegisterRequest;
import com.example.demo.service.AuthService;

import jakarta.validation.Valid;

/**
 * REST endpoints for BrewBuddy AI user registration, session identity, and CSRF token lookup.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/register")
	public ResponseEntity<AuthUserResponse> register(@Valid @RequestBody RegisterRequest request) {
		UserAccount created = this.authService.registerUser(request);
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(new AuthUserResponse(created.getUsername(), "Account created successfully."));
	}

	@GetMapping("/me")
	public ResponseEntity<AuthUserResponse> currentUser(Authentication authentication) {
		if (authentication == null || !authentication.isAuthenticated()) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
		}
		return ResponseEntity.ok(new AuthUserResponse(authentication.getName(), "Authenticated"));
	}

	@GetMapping("/csrf")
	public Map<String, String> csrf(CsrfToken csrfToken) {
		return Map.of(
				"token", csrfToken.getToken(),
				"parameterName", csrfToken.getParameterName(),
				"headerName", csrfToken.getHeaderName());
	}
}
