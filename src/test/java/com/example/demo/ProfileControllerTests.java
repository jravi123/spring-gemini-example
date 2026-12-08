package com.example.demo;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.example.demo.config.SecurityConfig;
import com.example.demo.config.WebConfig;
import com.example.demo.exception.GlobalExceptionHandler;
import com.example.demo.service.AuthService;
import com.example.demo.service.DatastoreProfileService;

import jakarta.servlet.http.Cookie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = { AuthController.class, ProfileController.class })
@Import({ SecurityConfig.class, WebConfig.class, AuthService.class, DatastoreProfileService.class, GlobalExceptionHandler.class })
class ProfileControllerTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private UserAccountRepository userAccountRepository;

	private Cookie fetchXsrfCookie() throws Exception {
		MvcResult result = mockMvc.perform(get("/login.html"))
				.andExpect(status().isOk())
				.andReturn();
		Cookie xsrfCookie = result.getResponse().getCookie("XSRF-TOKEN");
		assertThat(xsrfCookie).isNotNull();
		return xsrfCookie;
	}

	// =========================================================================
	// Authorization & CSRF Protection Tests
	// =========================================================================

	@Test
	void unauthenticatedUsersCannotAccessProfilePageOrEndpoints() throws Exception {
		mockMvc.perform(get("/profile.html"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(get("/profile"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(get("/api/profile"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(put("/api/profile")
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "firstName": "Jane",
						  "lastName": "Doe",
						  "email": "jane@example.com"
						}
						"""))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(delete("/api/profile")
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "password": "secret" }
						"""))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));
	}

	@Test
	void profileMutationsRequireValidCsrfToken() throws Exception {
		mockMvc.perform(put("/api/profile")
				.with(user("Barista"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "firstName": "Jane",
						  "lastName": "Doe",
						  "email": "jane@example.com"
						}
						"""))
				.andExpect(status().isForbidden());

		mockMvc.perform(delete("/api/profile")
				.with(user("Barista"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "password": "secret" }
						"""))
				.andExpect(status().isForbidden());
	}

	@Test
	void authenticatedUserCannotViewModifyOrDeleteAnotherUsersAccount() throws Exception {
		String aliceHash = passwordEncoder.encode("alicePass99");
		UserAccount alice = new UserAccount(
				"alice", "Alice", aliceHash, "ROLE_USER",
				"Alice", "Smith", "alice@brewbuddy.ai", Instant.parse("2026-01-01T00:00:00Z"));
		when(userAccountRepository.findById("alice")).thenReturn(Optional.of(alice));
		when(userAccountRepository.save(any(UserAccount.class))).thenAnswer(inv -> inv.getArgument(0));

		Cookie xsrfCookie = fetchXsrfCookie();

		// Attempt to inject Bob's username/id in PUT payload while authenticated as Alice
		mockMvc.perform(put("/api/profile")
				.with(user("Alice"))
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "id": "bob",
						  "username": "Bob",
						  "role": "ROLE_ADMIN",
						  "firstName": "AliceUpdated",
						  "lastName": "SmithUpdated",
						  "email": "alice.new@brewbuddy.ai"
						}
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("Alice"))
				.andExpect(jsonPath("$.firstName").value("AliceUpdated"));

		// Verify Bob was never queried, modified, or deleted
		verify(userAccountRepository, never()).findById("bob");
		verify(userAccountRepository, never()).deleteById("bob");

		ArgumentCaptor<UserAccount> savedCaptor = ArgumentCaptor.forClass(UserAccount.class);
		verify(userAccountRepository).save(savedCaptor.capture());
		assertThat(savedCaptor.getValue().getId()).isEqualTo("alice");
		assertThat(savedCaptor.getValue().getUsername()).isEqualTo("Alice");
		assertThat(savedCaptor.getValue().getRole()).isEqualTo("ROLE_USER");
	}

	// =========================================================================
	// Profile Retrieval & Day 1 Compatibility Tests
	// =========================================================================

	@Test
	void getProfileReturnsProfileFieldsWithoutPasswordHash() throws Exception {
		UserAccount account = new UserAccount(
				"espressofan", "EspressoFan", "$2a$10$secrethash", "ROLE_USER",
				"Elena", "Roast", "elena@brewbuddy.ai", Instant.parse("2026-03-10T12:00:00Z"));
		when(userAccountRepository.findById("espressofan")).thenReturn(Optional.of(account));

		mockMvc.perform(get("/profile.html").with(user("EspressoFan")))
				.andExpect(status().isOk());

		mockMvc.perform(get("/profile").with(user("EspressoFan")))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/profile").with(user("EspressoFan")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("EspressoFan"))
				.andExpect(jsonPath("$.firstName").value("Elena"))
				.andExpect(jsonPath("$.lastName").value("Roast"))
				.andExpect(jsonPath("$.email").value("elena@brewbuddy.ai"))
				.andExpect(jsonPath("$.profileComplete").value(true))
				.andExpect(jsonPath("$.passwordHash").doesNotExist())
				.andExpect(jsonPath("$.password").doesNotExist());
	}

	@Test
	void day1LegacyAccountWithoutProfileFieldsCanAuthenticateViewAndUpdateProfile() throws Exception {
		String encoded = passwordEncoder.encode("legacyPass99");
		UserAccount day1User = new UserAccount(
				"day1user", "Day1User", encoded, "ROLE_USER", Instant.parse("2026-01-01T00:00:00Z"));
		when(userAccountRepository.findById("day1user")).thenReturn(Optional.of(day1User));
		when(userAccountRepository.save(any(UserAccount.class))).thenAnswer(inv -> inv.getArgument(0));

		Cookie xsrfCookie = fetchXsrfCookie();

		// Legacy login still works
		MvcResult loginResult = mockMvc.perform(post("/login")
				.cookie(xsrfCookie)
				.param("_csrf", xsrfCookie.getValue())
				.param("username", "Day1User")
				.param("password", "legacyPass99"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/"))
				.andExpect(authenticated().withUsername("Day1User"))
				.andReturn();

		MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
		assertThat(session).isNotNull();

		// Legacy profile loads cleanly with profileComplete=false
		mockMvc.perform(get("/api/profile").session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("Day1User"))
				.andExpect(jsonPath("$.firstName").isEmpty())
				.andExpect(jsonPath("$.lastName").isEmpty())
				.andExpect(jsonPath("$.email").isEmpty())
				.andExpect(jsonPath("$.profileComplete").value(false));

		Cookie activeXsrf = loginResult.getResponse().getCookie("XSRF-TOKEN");
		if (activeXsrf == null || activeXsrf.getValue().isEmpty()) {
			activeXsrf = fetchXsrfCookie();
		}

		// Legacy user completes their profile
		mockMvc.perform(put("/api/profile")
				.session(session)
				.cookie(activeXsrf)
				.header("X-XSRF-TOKEN", activeXsrf.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "firstName": "Alex",
						  "lastName": "Morgan",
						  "email": "alex.morgan@brewbuddy.ai"
						}
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("Day1User"))
				.andExpect(jsonPath("$.firstName").value("Alex"))
				.andExpect(jsonPath("$.lastName").value("Morgan"))
				.andExpect(jsonPath("$.email").value("alex.morgan@brewbuddy.ai"))
				.andExpect(jsonPath("$.profileComplete").value(true));
	}

	// =========================================================================
	// Profile Update & Validation Tests
	// =========================================================================

	@Test
	void updateProfileValidatesInputAndRejectsBadData() throws Exception {
		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(put("/api/profile")
				.with(user("EspressoFan"))
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "firstName": "   ",
						  "lastName": "",
						  "email": "invalid-email"
						}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Invalid Request Parameters"));

		verify(userAccountRepository, never()).save(any());
	}

	@Test
	void registerRejectsMismatchedPasswordConfirmation() throws Exception {
		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/api/auth/register")
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "username": "MochaFan",
						  "firstName": "Mocha",
						  "lastName": "Lover",
						  "email": "mocha@brewbuddy.ai",
						  "password": "password123",
						  "confirmPassword": "differentPassword"
						}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Invalid Request Parameters"))
				.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Passwords do not match")));

		verify(userAccountRepository, never()).save(any());
	}

	// =========================================================================
	// Account Deletion & Session Invalidation Tests
	// =========================================================================

	@Test
	void deleteProfileRejectsBlankOrIncorrectPasswordWithoutDeleting() throws Exception {
		String encoded = passwordEncoder.encode("realPassword99");
		UserAccount stored = new UserAccount(
				"barista", "Barista", encoded, "ROLE_USER",
				"Ben", "Brew", "ben@brewbuddy.ai", Instant.now());
		when(userAccountRepository.findById("barista")).thenReturn(Optional.of(stored));

		Cookie xsrfCookie = fetchXsrfCookie();

		// Blank password -> 400
		mockMvc.perform(delete("/api/profile")
				.with(user("Barista"))
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "password": "   " }
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Invalid Request Parameters"));

		// Wrong password -> 403
		mockMvc.perform(delete("/api/profile")
				.with(user("Barista"))
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "password": "wrongPassword" }
						"""))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.title").value("Invalid Password"));

		verify(userAccountRepository, never()).deleteById(any());
	}

	@Test
	void deleteProfileDeletesAccountAndInvalidatesSessionWhenPasswordMatches() throws Exception {
		String encoded = passwordEncoder.encode("lattePass99");
		UserAccount stored = new UserAccount(
				"barista", "Barista", encoded, "ROLE_USER",
				"Ben", "Brew", "ben@brewbuddy.ai", Instant.now());
		when(userAccountRepository.findById("barista")).thenReturn(Optional.of(stored));

		Cookie xsrfCookie = fetchXsrfCookie();

		MvcResult loginResult = mockMvc.perform(post("/login")
				.cookie(xsrfCookie)
				.param("_csrf", xsrfCookie.getValue())
				.param("username", "Barista")
				.param("password", "lattePass99"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/"))
				.andReturn();

		MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
		assertThat(session).isNotNull();

		Cookie postLoginXsrf = loginResult.getResponse().getCookie("XSRF-TOKEN");
		Cookie activeXsrf = (postLoginXsrf != null && !postLoginXsrf.getValue().isEmpty())
				? postLoginXsrf
				: fetchXsrfCookie();

		mockMvc.perform(delete("/api/profile")
				.session(session)
				.cookie(activeXsrf)
				.header("X-XSRF-TOKEN", activeXsrf.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "password": "lattePass99" }
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.message").value("Your account has been permanently deleted."))
				.andExpect(unauthenticated());

		verify(userAccountRepository).deleteById("barista");
		assertThat(session.isInvalid()).isTrue();
	}
}
