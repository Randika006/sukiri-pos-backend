package com.sukiri.pos;

import com.sukiri.pos.entity.Role;
import com.sukiri.pos.entity.User;
import java.util.UUID;

public final class TestUsers {

	private TestUsers() {
	}

	/** A new user with a unique name, not yet saved. The hash matches no password. */
	public static User create(String fullName, Role role) {
		User user = new User("test-" + UUID.randomUUID());
		user.setFullName(fullName);
		user.setRole(role);
		user.setPassword("no password", false);
		return user;
	}

}
