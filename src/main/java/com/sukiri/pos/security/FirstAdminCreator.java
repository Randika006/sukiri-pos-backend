package com.sukiri.pos.security;

import com.sukiri.pos.config.AppProperties;
import com.sukiri.pos.entity.Role;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.repo.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** Creates the first admin when there are no users, so that someone can log in. */
@Component
@Order(1)
class FirstAdminCreator implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(FirstAdminCreator.class);

	private final AppProperties.BootstrapAdmin settings;

	private final UserRepository users;

	private final PasswordChecker passwords;

	FirstAdminCreator(AppProperties properties, UserRepository users, PasswordChecker passwords) {
		this.settings = properties.bootstrapAdmin();
		this.users = users;
		this.passwords = passwords;
	}

	@Override
	public void run(ApplicationArguments arguments) {
		if (users.count() > 0) {
			return;
		}
		if (!StringUtils.hasText(settings.username()) || !StringUtils.hasText(settings.password())) {
			log.warn("There are no users. Set BOOTSTRAP_ADMIN_USER and BOOTSTRAP_ADMIN_PASSWORD, then restart.");
			return;
		}
		User admin = new User(settings.username().strip());
		admin.setFullName("Administrator");
		admin.setRole(Role.ADMIN);
		admin.setPassword(passwords.hash(settings.password(), "password"), true);
		users.save(admin);
		log.info("Created the first admin, who must change the password when logging in.");
	}

}
