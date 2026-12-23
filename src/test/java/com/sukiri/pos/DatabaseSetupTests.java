package com.sukiri.pos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class DatabaseSetupTests {

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private Clock clock;

	@Test
	void databaseSessionFollowsTheLockingRules() {
		assertThat(jdbc.queryForObject("SELECT @@transaction_isolation", String.class)).isEqualTo("READ-COMMITTED");
		assertThat(jdbc.queryForObject("SELECT @@innodb_lock_wait_timeout", Integer.class)).isEqualTo(5);
		assertThat(jdbc.queryForObject("SELECT TIMESTAMPDIFF(MINUTE, UTC_TIMESTAMP(), NOW())", Integer.class)).isZero();
	}

	@Test
	void applicationAccountCannotChangeTheSchema() {
		assertThatThrownBy(() -> jdbc.execute("CREATE TABLE not_allowed (id INT)"))
			.isInstanceOf(DataAccessException.class)
			.rootCause()
			.hasMessageContaining("denied");
	}

	@Test
	void clockUsesSriLankaTime() {
		assertThat(clock.getZone()).isEqualTo(ZoneId.of("Asia/Colombo"));
	}

}
