package com.sukiri.pos.dto.mapper;

import com.sukiri.pos.dto.response.UserResponse;
import com.sukiri.pos.entity.User;

public final class UserMapper {

	private UserMapper() {
	}

	public static UserResponse toResponse(User user) {
		return new UserResponse(user.getId(), user.getUsername(), user.getFullName(), user.getRole(), user.isActive(),
				user.isMustChangePassword(), user.getVersion());
	}

}
