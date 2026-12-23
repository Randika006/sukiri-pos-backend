package com.sukiri.pos.security;

import com.sukiri.pos.entity.Role;
import com.sukiri.pos.entity.User;
import java.util.List;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/** The logged-in user, as read from the database for this request */
public record CurrentUser(Long id, String username, Role role, boolean mustChangePassword) {

	public static CurrentUser get() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.getPrincipal() instanceof CurrentUser user) {
			return user;
		}
		throw new IllegalStateException("No user is logged in.");
	}

	public static AbstractAuthenticationToken authenticationOf(User user) {
		CurrentUser principal = new CurrentUser(user.getId(), user.getUsername(), user.getRole(),
				user.isMustChangePassword());
		List<GrantedAuthority> roles = user.isMustChangePassword() ? List.of()
				: List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole()));
		return new UsernamePasswordAuthenticationToken(principal, null, roles);
	}

	public boolean isAdmin() {
		return role == Role.ADMIN;
	}

}
