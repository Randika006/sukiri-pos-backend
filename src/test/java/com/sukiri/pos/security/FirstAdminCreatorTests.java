package com.sukiri.pos.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sukiri.pos.config.AppProperties;
import com.sukiri.pos.config.AppProperties.BootstrapAdmin;
import com.sukiri.pos.entity.Role;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.repo.UserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class FirstAdminCreatorTests {

	private final UserRepository users = mock(UserRepository.class);

	private final PasswordChecker passwords = mock(PasswordChecker.class);

	private void start(String username, String password) {
		new FirstAdminCreator(new AppProperties(null, null, null, new BootstrapAdmin(username, password)), users,
				passwords)
			.run(null);
	}

	@Test
	void createsAnAdminWhoMustChangeThePassword() {
		when(passwords.hash("from-env", "password")).thenReturn("hash");

		start("admin", "from-env");

		ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
		verify(users).save(saved.capture());
		assertThat(saved.getValue().getUsername()).isEqualTo("admin");
		assertThat(saved.getValue().getRole()).isEqualTo(Role.ADMIN);
		assertThat(saved.getValue().getPasswordHash()).isEqualTo("hash");
		assertThat(saved.getValue().isMustChangePassword()).isTrue();
	}

	@Test
	void doesNothingWhenThereAreUsersOrNoSettings() {
		start("", "");
		when(users.count()).thenReturn(1L);
		start("admin", "from-env");

		verify(users, never()).save(any());
	}

}
