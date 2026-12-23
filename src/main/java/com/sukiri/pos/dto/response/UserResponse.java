package com.sukiri.pos.dto.response;

import com.sukiri.pos.entity.Role;

public record UserResponse(Long id, String username, String fullName, Role role, boolean active,
		boolean mustChangePassword, long version) {
}
