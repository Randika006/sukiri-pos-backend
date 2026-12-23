package com.sukiri.pos.service;

import com.sukiri.pos.dto.request.PasswordResetRequest;
import com.sukiri.pos.dto.request.UserCreateRequest;
import com.sukiri.pos.dto.request.UserUpdateRequest;
import com.sukiri.pos.dto.response.UserResponse;
import java.util.List;

public interface UserService {

	List<UserResponse> list();

	UserResponse get(Long id);

	UserResponse create(UserCreateRequest request);

	UserResponse update(Long id, UserUpdateRequest request);

	/** Sets a temporary password and ends the user's logins. */
	UserResponse resetPassword(Long id, PasswordResetRequest request);

}
