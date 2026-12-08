package com.example.demo;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.example.demo.config.SecurityConfig;
import com.example.demo.config.WebConfig;
import com.example.demo.dto.AiResponse;
import com.example.demo.dto.RegisterRequest;
import com.example.demo.exception.DuplicateUsernameException;
import com.example.demo.exception.GlobalExceptionHandler;
import com.example.demo.service.AuthService;

import jakarta.servlet.http.Cookie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = { AuthController.class, AiController.class })
@Import({ SecurityConfig.class, WebConfig.class, AuthService.class, GlobalExceptionHandler.class })
class AuthSecurityTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private UserAccountRepository userAccountRepository;

	@MockitoBean
	private BackendService backendService;

	private Cookie fetchXsrfCookie() throws Exception {
		MvcResult result = mockMvc.perform(get("/login.html"))
				.andExpect(status().isOk())
				.andReturn();
		Cookie xsrfCookie = result.getResponse().getCookie("XSRF-TOKEN");
		assertThat(xsrfCookie).isNotNull();
		return xsrfCookie;
	}

	// =========================================================================
	// Unauthenticated Access Protection & Public Routes
	// =========================================================================

	@Test
	void unauthenticatedUsersAreRedirectedToLoginPage() throws Exception {
		mockMvc.perform(get("/"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(get("/index.html"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(get("/user.html"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(get("/ai/users"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(get("/api/auth/me"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));
	}

	@Test
	void unauthenticatedBackendPostIsRejected() throws Exception {
		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/ai/plan")
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "destination": "Paris" }
						"""))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));
	}

	@Test
	void loginRegisterAndStaticAuthAssetsArePublic() throws Exception {
		mockMvc.perform(get("/login.html"))
				.andExpect(status().isOk())
				.andExpect(cookie().exists("XSRF-TOKEN"));

		mockMvc.perform(get("/login"))
				.andExpect(status().isOk());

		mockMvc.perform(get("/register.html"))
				.andExpect(status().isOk())
				.andExpect(cookie().exists("XSRF-TOKEN"));

		mockMvc.perform(get("/register"))
				.andExpect(status().isOk());

		mockMvc.perform(get("/css/styles.css"))
				.andExpect(status().isOk());

		mockMvc.perform(get("/js/auth.js"))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/auth/csrf"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.token").isNotEmpty());
	}

	// =========================================================================
	// Registration & BCrypt Storage Tests
	// =========================================================================

	@Test
	void registerStoresUsernameAndBCryptHashedPasswordInDatastore() throws Exception {
		when(userAccountRepository.existsById("espressofan")).thenReturn(false);
		when(userAccountRepository.save(any(UserAccount.class))).thenAnswer(inv -> inv.getArgument(0));

		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/api/auth/register")
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "username": "EspressoFan",
						  "firstName": "Elena",
						  "lastName": "Roast",
						  "email": "elena@brewbuddy.ai",
						  "password": "mySecretPassword123",
						  "confirmPassword": "mySecretPassword123"
						}
						"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.username").value("EspressoFan"))
				.andExpect(jsonPath("$.message").value("Account created successfully."))
				.andExpect(jsonPath("$.password").doesNotExist())
				.andExpect(jsonPath("$.passwordHash").doesNotExist());

		ArgumentCaptor<UserAccount> captor = ArgumentCaptor.forClass(UserAccount.class);
		verify(userAccountRepository).save(captor.capture());

		UserAccount saved = captor.getValue();
		assertThat(saved.getId()).isEqualTo("espressofan");
		assertThat(saved.getUsername()).isEqualTo("EspressoFan");
		assertThat(saved.getFirstName()).isEqualTo("Elena");
		assertThat(saved.getLastName()).isEqualTo("Roast");
		assertThat(saved.getEmail()).isEqualTo("elena@brewbuddy.ai");
		assertThat(saved.getPasswordHash()).isNotEqualTo("mySecretPassword123");
		assertThat(saved.getPasswordHash()).startsWith("$2");
		assertThat(passwordEncoder.matches("mySecretPassword123", saved.getPasswordHash())).isTrue();
		assertThat(saved.getRole()).isEqualTo("ROLE_USER");
	}

	@Test
	void registerRejectsDuplicateUsernameWithConflictError() throws Exception {
		when(userAccountRepository.existsById("coffeelover")).thenReturn(true);

		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/api/auth/register")
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "username": "CoffeeLover",
						  "firstName": "Sam",
						  "lastName": "Latte",
						  "email": "sam@brewbuddy.ai",
						  "password": "password123",
						  "confirmPassword": "password123"
						}
						"""))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Username Already Exists"))
				.andExpect(jsonPath("$.detail").value("Username 'CoffeeLover' is already taken. Please choose another username."));
	}

	@Test
	void registerRejectsInvalidInput() throws Exception {
		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/api/auth/register")
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "username": "ab",
						  "firstName": "",
						  "lastName": "Doe",
						  "email": "not-an-email",
						  "password": "123",
						  "confirmPassword": "456"
						}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Invalid Request Parameters"));
	}

	// =========================================================================
	// Login, Authenticated Access & Logout Tests
	// =========================================================================

	@Test
	void formLoginSucceedsWithValidCredentials() throws Exception {
		String encoded = passwordEncoder.encode("lattePass99");
		UserAccount stored = new UserAccount("barista", "Barista", encoded, "ROLE_USER", Instant.now());
		when(userAccountRepository.findById("barista")).thenReturn(Optional.of(stored));

		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/login")
				.cookie(xsrfCookie)
				.param("_csrf", xsrfCookie.getValue())
				.param("username", "Barista")
				.param("password", "lattePass99"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/"))
				.andExpect(authenticated().withUsername("Barista"));
	}

	@Test
	void formLoginFailsWithIncorrectPassword() throws Exception {
		String encoded = passwordEncoder.encode("correctPassword");
		UserAccount stored = new UserAccount("barista", "Barista", encoded, "ROLE_USER", Instant.now());
		when(userAccountRepository.findById("barista")).thenReturn(Optional.of(stored));

		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/login")
				.cookie(xsrfCookie)
				.param("_csrf", xsrfCookie.getValue())
				.param("username", "Barista")
				.param("password", "wrongPassword"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html?error=true"))
				.andExpect(unauthenticated());
	}

	@Test
	void formLoginFailsWhenUsernameDoesNotExist() throws Exception {
		when(userAccountRepository.findById("unknown")).thenReturn(Optional.empty());

		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/login")
				.cookie(xsrfCookie)
				.param("_csrf", xsrfCookie.getValue())
				.param("username", "unknown")
				.param("password", "anyPassword"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html?error=true"))
				.andExpect(unauthenticated());
	}

	@Test
	void authenticatedUserCanAccessProtectedPagesAndEndpoints() throws Exception {
		when(backendService.getAllUsers()).thenReturn(List.of(new User("Jane", "Doe")));
		when(backendService.generateTravelPlan(any()))
				.thenReturn(new AiResponse("prompt", "markdown", "<p>markdown</p>"));

		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(get("/").with(user("Barista")))
				.andExpect(status().isOk());

		mockMvc.perform(get("/user.html").with(user("Barista")))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/auth/me").with(user("Barista")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("Barista"));

		mockMvc.perform(get("/ai/users").with(user("Barista")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].firstName").value("Jane"));

		mockMvc.perform(post("/ai/plan")
				.with(user("Barista"))
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "destination": "Seattle" }
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.markdown").value("markdown"));
	}

	@Test
	void logoutInvalidatesSessionAndRedirectsToLogin() throws Exception {
		String encoded = passwordEncoder.encode("lattePass99");
		UserAccount stored = new UserAccount("barista", "Barista", encoded, "ROLE_USER", Instant.now());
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

		// Note: CsrfAuthenticationStrategy rotates the CSRF token on login; fetch current cookie if rotated
		Cookie postLoginXsrf = loginResult.getResponse().getCookie("XSRF-TOKEN");
		Cookie activeXsrf = (postLoginXsrf != null && !postLoginXsrf.getValue().isEmpty())
				? postLoginXsrf
				: fetchXsrfCookie();

		mockMvc.perform(post("/logout")
				.session(session)
				.cookie(activeXsrf)
				.param("_csrf", activeXsrf.getValue()))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html?logout=true"))
				.andExpect(unauthenticated());

		assertThat(session.isInvalid()).isTrue();
	}

	// =========================================================================
	// AuthService Unit Tests
	// =========================================================================

	@Test
	void authServiceThrowsOnDuplicateAndLoadsUserDetails() {
		UserAccountRepository repo = mock(UserAccountRepository.class);
		PasswordEncoder encoder = new BCryptPasswordEncoder();
		AuthService service = new AuthService(repo, encoder);

		when(repo.existsById("roaster")).thenReturn(false);
		when(repo.save(any(UserAccount.class))).thenAnswer(inv -> inv.getArgument(0));

		UserAccount created = service.registerUser(new RegisterRequest(
				"Roaster", "Riley", "Beans", "riley@brewbuddy.ai", "strongPass1", "strongPass1"));
		assertThat(created.getUsername()).isEqualTo("Roaster");
		assertThat(created.getFirstName()).isEqualTo("Riley");
		assertThat(created.getLastName()).isEqualTo("Beans");
		assertThat(created.getEmail()).isEqualTo("riley@brewbuddy.ai");
		assertThat(encoder.matches("strongPass1", created.getPasswordHash())).isTrue();

		when(repo.existsById("roaster")).thenReturn(true);
		assertThatThrownBy(() -> service.registerUser(new RegisterRequest(
				"roaster", "Riley", "Beans", "riley@brewbuddy.ai", "strongPass1", "strongPass1")))
				.isInstanceOf(DuplicateUsernameException.class)
				.hasMessageContaining("already taken");

		when(repo.findById("roaster")).thenReturn(Optional.of(created));
		UserDetails details = service.loadUserByUsername("ROASTER");
		assertThat(details.getUsername()).isEqualTo("Roaster");
		assertThat(details.getPassword()).isEqualTo(created.getPasswordHash());

		assertThatThrownBy(() -> service.loadUserByUsername("   "))
				.isInstanceOf(UsernameNotFoundException.class);
	}
}
