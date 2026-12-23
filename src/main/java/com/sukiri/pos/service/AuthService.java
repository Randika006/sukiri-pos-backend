package com.sukiri.pos.service;

import com.sukiri.pos.dto.request.ChangePasswordRequest;
import com.sukiri.pos.dto.request.LoginRequest;
import com.sukiri.pos.dto.response.SessionResponse;
import com.sukiri.pos.dto.response.UserResponse;

/** The device is the caller's network address, used to limit wrong passwords. */
public interface AuthService {

	/** @param refreshToken goes into the cookie, never into the response body */
	record NewSession(SessionResponse response, String refreshToken) {
	}

	NewSession login(LoginRequest request, String device);

	/** @param refreshToken null when the browser sent no cookie */
	SessionResponse refresh(String refreshToken);

	void logout(String refreshToken);

	UserResponse me();

	/** Ends every login of the user and starts a new one for the caller. */
	NewSession changePassword(ChangePasswordRequest request, String device);

}
