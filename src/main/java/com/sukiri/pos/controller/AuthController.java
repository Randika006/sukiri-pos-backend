package com.sukiri.pos.controller;

import com.sukiri.pos.config.AppProperties;
import com.sukiri.pos.dto.request.ChangePasswordRequest;
import com.sukiri.pos.dto.request.LoginRequest;
import com.sukiri.pos.dto.response.SessionResponse;
import com.sukiri.pos.dto.response.UserResponse;
import com.sukiri.pos.service.AuthService;
import com.sukiri.pos.service.AuthService.NewSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
class AuthController {

	private static final String COOKIE = "refresh_token";

	private final AuthService service;

	private final Duration cookieLifetime;

	AuthController(AuthService service, AppProperties properties) {
		this.service = service;
		this.cookieLifetime = properties.security().refreshTokenLifetime();
	}

	@PostMapping("/login")
	ResponseEntity<SessionResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
		return withCookie(service.login(request, http.getRemoteAddr()));
	}

	@PostMapping("/refresh")
	SessionResponse refresh(@CookieValue(name = COOKIE, required = false) String refreshToken) {
		return service.refresh(refreshToken);
	}

	@PostMapping("/logout")
	ResponseEntity<Void> logout(@CookieValue(name = COOKIE, required = false) String refreshToken) {
		service.logout(refreshToken);
		return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO)).build();
	}

	@GetMapping("/me")
	UserResponse me() {
		return service.me();
	}

	@PostMapping("/change-password")
	ResponseEntity<SessionResponse> changePassword(@Valid @RequestBody ChangePasswordRequest request,
			HttpServletRequest http) {
		return withCookie(service.changePassword(request, http.getRemoteAddr()));
	}

	private ResponseEntity<SessionResponse> withCookie(NewSession session) {
		return ResponseEntity.ok()
			.header(HttpHeaders.SET_COOKIE, cookie(session.refreshToken(), cookieLifetime))
			.body(session.response());
	}

	/** Browsers accept a Secure cookie from http://localhost, so development needs no exception. */
	private static String cookie(String value, Duration lifetime) {
		return ResponseCookie.from(COOKIE, value)
			.httpOnly(true)
			.secure(true)
			.sameSite("Strict")
			.path("/api/auth")
			.maxAge(lifetime)
			.build()
			.toString();
	}

}
