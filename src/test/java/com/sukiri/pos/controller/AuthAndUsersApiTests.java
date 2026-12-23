package com.sukiri.pos.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.sukiri.pos.dto.request.ApprovalRequest;
import com.sukiri.pos.entity.Approval;
import com.sukiri.pos.entity.ApprovalAction;
import com.sukiri.pos.entity.Role;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.security.CurrentUser;
import com.sukiri.pos.service.ApprovalService;
import com.sukiri.pos.service.ApprovalService.Approver;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Uses real logins and a clock that the tests move. Each test is rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthAndUsersApiTests {

	private static final String PASSWORD = "correct-horse";

	@TestConfiguration
	static class ClockConfiguration {

		@Bean
		@Primary
		MovableClock movableClock() {
			return new MovableClock();
		}

	}

	static class MovableClock extends Clock {

		private Duration offset = Duration.ZERO;

		void advance(Duration duration) {
			offset = offset.plus(duration);
		}

		@Override
		public Instant instant() {
			return Instant.now().plus(offset);
		}

		@Override
		public ZoneId getZone() {
			return ZoneId.of("Asia/Colombo");
		}

		@Override
		public Clock withZone(ZoneId zone) {
			throw new UnsupportedOperationException();
		}

	}

	private record Reply(int status, String body, String cookieHeader) {

		<T> T read(String path) {
			return JsonPath.read(body, path);
		}

		Reply expect(int expected) {
			assertThat(status).as(body).isEqualTo(expected);
			return this;
		}

		Reply expect(int expected, String code) {
			expect(expected);
			assertThat(this.<String>read("$.code")).isEqualTo(code);
			return this;
		}

		String token() {
			return read("$.accessToken");
		}

		Cookie cookie() {
			return new Cookie("refresh_token", cookieHeader.split("[=;]")[1]);
		}

	}

	@Autowired
	private MockMvc mvc;

	@Autowired
	private MovableClock clock;

	@Autowired
	private UserRepository users;

	@Autowired
	private PasswordEncoder encoder;

	@Autowired
	private ApprovalService approvals;

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private JdbcTemplate jdbc;

	private User admin;

	private User cashier;

	@BeforeEach
	void addUsers() {
		jdbc.update("UPDATE users SET active = FALSE");
		admin = add("Admin", Role.ADMIN, false);
		cashier = add("Nimal", Role.CASHIER, false);
	}

	@AfterEach
	void logOut() {
		SecurityContextHolder.clearContext();
	}

	private User add(String fullName, Role role, boolean temporaryPassword) {
		User user = new User(fullName + "-" + UUID.randomUUID());
		user.setFullName(fullName);
		user.setRole(role);
		user.setPassword(encoder.encode(PASSWORD), temporaryPassword);
		return users.saveAndFlush(user);
	}

	private Reply send(MockHttpServletRequestBuilder request, String token) throws Exception {
		if (token != null) {
			request.header("Authorization", "Bearer " + token);
		}
		entityManager.flush();
		entityManager.clear();
		MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
		entityManager.flush();
		entityManager.clear();
		return new Reply(response.getStatus(), response.getContentAsString(), response.getHeader("Set-Cookie"));
	}

	private Reply read(String path, String token) throws Exception {
		return send(get(path), token);
	}

	private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
		return request.contentType(MediaType.APPLICATION_JSON).content(body);
	}

	private Reply login(String username, String password, String device) throws Exception {
		return send(json(post("/api/auth/login"),
				"{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password))
			.with(request -> {
				request.setRemoteAddr(device);
				return request;
			}), null);
	}

	private Reply login(User user) throws Exception {
		return login(user.getUsername(), PASSWORD, "10.0.0.1").expect(200);
	}

	private Reply refresh(Cookie cookie) throws Exception {
		return send(post("/api/auth/refresh").cookie(cookie), null);
	}

	private Reply changePassword(String current, String next, String token) throws Exception {
		return send(json(post("/api/auth/change-password"),
				"{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(current, next)), token);
	}

	private Reply update(User user, Role role, boolean active, long version, String token) throws Exception {
		return send(json(put("/api/users/" + user.getId()),
				"{\"fullName\":\"%s\",\"role\":\"%s\",\"active\":%s,\"version\":%d}".formatted(user.getFullName(), role,
						active, version)),
				token);
	}

	@Test
	void logsInAndKeepsTheRefreshTokenInAProtectedCookie() throws Exception {
		Reply login = login(cashier.getUsername().toUpperCase(), PASSWORD, "10.0.0.1").expect(200);

		assertThat(login.cookieHeader()).contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/api/auth",
				"Max-Age=43200");
		assertThat(login.body()).doesNotContain(login.cookie().getValue()).doesNotContainIgnoringCase("hash");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_token WHERE token_hash = ?", Integer.class,
				login.cookie().getValue()))
			.isZero();
		assertThat(read("/api/auth/me", login.token()).expect(200).<String>read("$.fullName")).isEqualTo("Nimal");
	}

	@Test
	void doesNotRevealWhyALoginFailed() throws Exception {
		User inactive = add("Gone", Role.CASHIER, false);
		inactive.setActive(false);

		Reply wrongPassword = login(cashier.getUsername(), "wrong", "10.0.0.2").expect(401, "BAD_CREDENTIALS");
		Reply unknownUser = login("nobody", PASSWORD, "10.0.0.2").expect(401, "BAD_CREDENTIALS");
		Reply inactiveUser = login(inactive.getUsername(), PASSWORD, "10.0.0.2").expect(401, "BAD_CREDENTIALS");

		assertThat(unknownUser.body()).isEqualTo(wrongPassword.body());
		assertThat(inactiveUser.body()).isEqualTo(wrongPassword.body());
	}

	@Test
	void fiveWrongPasswordsBlockThatUsernameOnThatDeviceForFiveMinutes() throws Exception {
		for (int i = 0; i < 5; i++) {
			login(cashier.getUsername(), "wrong", "10.0.0.3").expect(401, "BAD_CREDENTIALS");
		}
		login(cashier.getUsername(), PASSWORD, "10.0.0.3").expect(429, "TOO_MANY_ATTEMPTS");
		login(cashier.getUsername(), PASSWORD, "10.0.0.4").expect(200);
		login(admin.getUsername(), PASSWORD, "10.0.0.3").expect(200);

		clock.advance(Duration.ofMinutes(5));
		login(cashier.getUsername(), PASSWORD, "10.0.0.3").expect(200);
	}

	/** MySQL treats these names as equal, so each would otherwise have its own five attempts. */
	@Test
	void lookAlikeUsernamesDoNotGiveMoreAttempts() throws Exception {
		String name = cashier.getUsername();
		for (String username : List.of(name, name.toUpperCase(), name, name.toUpperCase(), name)) {
			login(username, "wrong", "10.0.0.8").expect(401, "BAD_CREDENTIALS");
		}
		login(name.toUpperCase(), PASSWORD, "10.0.0.8").expect(429, "TOO_MANY_ATTEMPTS");
		for (String lookAlike : List.of(name.replace("Nimal", "Nímal"), name.replace("Nimal", "\uFF2Eimal"),
				name.replace("Nimal", "N\u0131mal"), name.replace("Nimal", "Ni\u200Dmal"))) {
			login(lookAlike, PASSWORD, "10.0.0.8").expect(401, "BAD_CREDENTIALS");
		}
	}

	@Test
	void lookAlikeUsernamesCannotApprove() {
		SecurityContextHolder.getContext().setAuthentication(CurrentUser.authenticationOf(cashier));

		assertRefused(new ApprovalRequest(admin.getUsername().replace("Admin", "Ádmin"), PASSWORD),
				ErrorCode.APPROVAL_REJECTED);
	}

	@ParameterizedTest
	@ValueSource(strings = { "0", "\"0\"", "\"\"" })
	void aRoleMustBeNamed(String role) throws Exception {
		send(json(post("/api/users"),
				"{\"username\":\"%s\",\"fullName\":\"X\",\"role\":%s,\"password\":\"%s\"}"
					.formatted("new." + UUID.randomUUID(), role, PASSWORD)),
				login(admin).token())
			.expect(400, "VALIDATION_FAILED");
	}

	@Test
	void requiresALogin() throws Exception {
		read("/api/items", null).expect(401, "NOT_AUTHENTICATED");
		read("/api/nowhere", null).expect(401, "NOT_AUTHENTICATED");
		read("/api/items", "not-a-token").expect(401, "NOT_AUTHENTICATED");
		String token = login(cashier).token();
		String forged = token.substring(0, token.lastIndexOf('.') + 1) + "A".repeat(43);
		read("/api/items", forged).expect(401, "NOT_AUTHENTICATED");
		send(post("/api/auth/refresh"), null).expect(401, "NOT_AUTHENTICATED");
		refresh(new Cookie("refresh_token", "made-up")).expect(401, "NOT_AUTHENTICATED");
	}

	@Test
	void accessTokensLastFifteenMinutesAndLoginsTwelveHours() throws Exception {
		Reply login = login(cashier);
		clock.advance(Duration.ofMinutes(14));
		read("/api/items", login.token()).expect(200);
		clock.advance(Duration.ofMinutes(1));
		read("/api/items", login.token()).expect(401, "NOT_AUTHENTICATED");

		String renewed = refresh(login.cookie()).expect(200).token();
		read("/api/items", renewed).expect(200);

		clock.advance(Duration.ofHours(12));
		refresh(login.cookie()).expect(401, "NOT_AUTHENTICATED");
	}

	@Test
	void loggingOutEndsTheLoginAtOnce() throws Exception {
		Reply login = login(cashier);
		Reply other = login(cashier);

		Reply loggedOut = send(post("/api/auth/logout").cookie(login.cookie()), null).expect(204);

		assertThat(loggedOut.cookieHeader()).contains("Max-Age=0");
		read("/api/items", login.token()).expect(401, "NOT_AUTHENTICATED");
		refresh(login.cookie()).expect(401, "NOT_AUTHENTICATED");
		read("/api/items", other.token()).expect(200);
	}

	@Test
	void cashiersCanReadTheMenuButNotManageAnything() throws Exception {
		String token = login(cashier).token();
		read("/api/categories", token).expect(200);
		read("/api/items", token).expect(200);
		read("/api/reports/low-stock", token).expect(200);

		read("/api/users", token).expect(403, "FORBIDDEN");
		read("/api/ingredients", token).expect(403, "FORBIDDEN");
		read("/api/items/1/recipe", token).expect(403, "FORBIDDEN");
		send(json(post("/api/categories"), "{\"name\":\"Kottu\",\"sortOrder\":1}"), token).expect(403, "FORBIDDEN");
		update(cashier, Role.ADMIN, true, 0, token).expect(403, "FORBIDDEN");
	}

	@Test
	void roleChangesAndDeactivationWorkAtOnce() throws Exception {
		String adminToken = login(admin).token();
		Reply login = login(cashier);
		Reply promoted = update(cashier, Role.ADMIN, true, cashier.getVersion(), adminToken).expect(200);
		read("/api/users", login.token()).expect(200);

		int version = promoted.read("$.version");
		update(cashier, Role.CASHIER, true, cashier.getVersion(), adminToken).expect(409, "STALE_DATA");
		update(cashier, Role.CASHIER, false, version, adminToken).expect(200);
		read("/api/items", login.token()).expect(401, "NOT_AUTHENTICATED");
		refresh(login.cookie()).expect(401, "NOT_AUTHENTICATED");
	}

	@Test
	void keepsTheLastActiveAdmin() throws Exception {
		String token = login(admin).token();
		update(admin, Role.ADMIN, false, admin.getVersion(), token).expect(409, "LAST_ADMIN");
		update(admin, Role.CASHIER, true, admin.getVersion(), token).expect(409, "LAST_ADMIN");
		update(admin, Role.ADMIN, true, admin.getVersion(), token).expect(200);

		add("Second", Role.ADMIN, false);
		update(admin, Role.CASHIER, true, users.findById(admin.getId()).orElseThrow().getVersion(), token).expect(200);
	}

	@Test
	void newUsersMustReplaceTheirTemporaryPassword() throws Exception {
		String adminToken = login(admin).token();
		String username = "new." + UUID.randomUUID();
		String body = "{\"username\":\"%s\",\"fullName\":\"New Cashier\",\"role\":\"CASHIER\",\"password\":\"%s\"}"
			.formatted(username, PASSWORD);
		send(json(post("/api/users"), body), adminToken).expect(201);
		send(json(post("/api/users"), body), adminToken).expect(409, "DUPLICATE_NAME");

		Reply login = login(username, PASSWORD, "10.0.0.1").expect(200);
		assertThat(login.<Boolean>read("$.user.mustChangePassword")).isTrue();
		read("/api/auth/me", login.token()).expect(200);
		read("/api/items", login.token()).expect(403, "PASSWORD_CHANGE_REQUIRED");
		read("/api/users", login.token()).expect(403, "PASSWORD_CHANGE_REQUIRED");

		Reply wrong = changePassword("wrong", "a-new-password", login.token()).expect(400, "VALIDATION_FAILED");
		assertThat(wrong.<String>read("$.errors[0].field")).isEqualTo("currentPassword");
		changePassword(PASSWORD, PASSWORD, login.token()).expect(400, "VALIDATION_FAILED");
		changePassword(PASSWORD, "short", login.token()).expect(400, "VALIDATION_FAILED");
		changePassword(PASSWORD, "ම".repeat(30), login.token()).expect(400, "VALIDATION_FAILED");

		Reply changed = changePassword(PASSWORD, "a-new-password", login.token()).expect(200);
		read("/api/items", changed.token()).expect(200);
		read("/api/items", login.token()).expect(401, "NOT_AUTHENTICATED");
		login(username, PASSWORD, "10.0.0.1").expect(401, "BAD_CREDENTIALS");
		login(username, "a-new-password", "10.0.0.1").expect(200);
	}

	@Test
	void resettingAPasswordEndsTheUsersLogins() throws Exception {
		String adminToken = login(admin).token();
		Reply login = login(cashier);

		send(json(put("/api/users/" + cashier.getId() + "/password"), "{\"password\":\"temporary-1\"}"), adminToken)
			.expect(200);

		read("/api/auth/me", login.token()).expect(401, "NOT_AUTHENTICATED");
		assertThat(login(cashier.getUsername(), "temporary-1", "10.0.0.1").expect(200)
			.<Boolean>read("$.user.mustChangePassword")).isTrue();
	}

	@Test
	void validatesNewUsers() throws Exception {
		String token = login(admin).token();
		for (String username : List.of("ab", "has space", "")) {
			Reply refused = send(json(post("/api/users"),
					"{\"username\":\"%s\",\"fullName\":\"X\",\"role\":\"CASHIER\",\"password\":\"%s\"}"
						.formatted(username, PASSWORD)),
					token)
				.expect(400, "VALIDATION_FAILED");
			assertThat(refused.<String>read("$.errors[0].field")).isEqualTo("username");
		}
		read("/api/users/0", token).expect(404, "NOT_FOUND");
	}

	/** It is on every ticket and bill, and printers show other letters as "?" (SET-03). */
	@Test
	void aStaffNameCanBePrinted() throws Exception {
		String token = login(admin).token();
		Reply added = send(json(post("/api/users"),
				"{\"username\":\"new.%s\",\"fullName\":\"නිමල්\",\"role\":\"CASHIER\",\"password\":\"%s\"}"
					.formatted(UUID.randomUUID(), PASSWORD)),
				token)
			.expect(400, "VALIDATION_FAILED");
		assertThat(added.<String>read("$.errors[0].field")).isEqualTo("fullName");
		cashier.setFullName("José");
		update(cashier, Role.CASHIER, true, cashier.getVersion(), token).expect(400, "VALIDATION_FAILED");
	}

	@Test
	void recordsWhoChangedAUserWithoutAnyPassword() throws Exception {
		String token = login(admin).token();
		update(cashier, Role.ADMIN, true, cashier.getVersion(), token).expect(200);
		send(json(put("/api/users/" + cashier.getId() + "/password"), "{\"password\":\"temporary-1\"}"), token)
			.expect(200);

		List<Map<String, Object>> entries = jdbc.queryForList(
				"SELECT * FROM audit_log WHERE entity_type = 'USER' AND entity_id = ? ORDER BY id", cashier.getId());
		assertThat(entries).extracting(entry -> entry.get("action")).containsExactly("USER_UPDATED", "PASSWORD_RESET");
		assertThat(entries).extracting(entry -> entry.get("user_id")).containsOnly(admin.getId());
		assertThat((String) entries.getFirst().get("before_value")).contains("\"role\":\"CASHIER\"");
		assertThat((String) entries.getFirst().get("after_value")).contains("\"role\":\"ADMIN\"");
		assertThat(entries.toString()).doesNotContain("temporary-1", "$2a$");
	}

	@Test
	void anAdminApprovesOnTheCashiersScreen() {
		SecurityContextHolder.getContext().setAuthentication(CurrentUser.authenticationOf(cashier));

		Approver approver = approvals.check(new ApprovalRequest(admin.getUsername(), PASSWORD), "10.0.0.5");
		Approval approval = approvals.record(ApprovalAction.VOID_ORDER, null, approver, "Wrong table");
		entityManager.flush();
		entityManager.clear();

		Approval saved = entityManager.find(Approval.class, approval.getId());
		assertThat(saved.getRequestedBy().getId()).isEqualTo(cashier.getId());
		assertThat(saved.getApprovedBy().getId()).isEqualTo(admin.getId());
		assertThat(saved.getReason()).isEqualTo("Wrong table");
	}

	@Test
	void refusesApprovalFromAnyoneElse() {
		User newAdmin = add("New Admin", Role.ADMIN, true);
		SecurityContextHolder.getContext().setAuthentication(CurrentUser.authenticationOf(cashier));

		assertRefused(null, ErrorCode.APPROVAL_REQUIRED);
		assertRefused(new ApprovalRequest(cashier.getUsername(), PASSWORD), ErrorCode.APPROVAL_REJECTED);
		assertRefused(new ApprovalRequest(newAdmin.getUsername(), PASSWORD), ErrorCode.APPROVAL_REJECTED);
		for (int i = 0; i < 5; i++) {
			assertRefused(new ApprovalRequest(admin.getUsername(), "wrong"), ErrorCode.APPROVAL_REJECTED);
		}
		assertRefused(new ApprovalRequest(admin.getUsername(), PASSWORD), ErrorCode.TOO_MANY_ATTEMPTS);
	}

	@Test
	void anAdminNeedsNoSecondApproval() {
		SecurityContextHolder.getContext().setAuthentication(CurrentUser.authenticationOf(admin));

		assertThat(approvals.check(null, "10.0.0.6").userId()).isEqualTo(admin.getId());
	}

	private void assertRefused(ApprovalRequest request, ErrorCode code) {
		assertThatThrownBy(() -> approvals.check(request, "10.0.0.7")).isInstanceOf(ApiException.class)
			.extracting(exception -> ((ApiException) exception).getCode())
			.isEqualTo(code);
	}

	@Test
	void approvalsAndAuditCannotBeRewritten() {
		for (String table : List.of("approval", "audit_log")) {
			assertThatThrownBy(() -> jdbc.update("DELETE FROM " + table)).rootCause().hasMessageContaining("denied");
			assertThatThrownBy(() -> jdbc.update("UPDATE " + table + " SET created_at = NOW()")).rootCause()
				.hasMessageContaining("denied");
		}
	}

	@Test
	void onlyTheConfiguredFrontendCanReadReplies() throws Exception {
		MockHttpServletResponse response = mvc
			.perform(options("/api/users").header("Origin", "http://localhost:5173")
				.header("Access-Control-Request-Method", "GET")
				.header("Access-Control-Request-Headers", "authorization"))
			.andReturn()
			.getResponse();
		assertThat(response.getStatus()).isEqualTo(200);
		assertThat(response.getHeader("Access-Control-Allow-Origin")).isEqualTo("http://localhost:5173");
		assertThat(response.getHeader("Access-Control-Allow-Credentials")).isEqualTo("true");
		// The browser must be able to read a refusal, or it cannot tell that the login has ended.
		assertThat(mvc.perform(get("/api/items").header("Origin", "http://localhost:5173"))
			.andReturn()
			.getResponse()
			.getHeader("Access-Control-Allow-Origin")).isEqualTo("http://localhost:5173");
		assertThat(mvc.perform(get("/api/items").header("Origin", "http://example.com"))
			.andReturn()
			.getResponse()
			.getStatus()).isEqualTo(403);
	}

}
