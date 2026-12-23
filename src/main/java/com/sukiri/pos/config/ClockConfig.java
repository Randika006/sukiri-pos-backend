package com.sukiri.pos.config;

import java.time.Clock;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

	/**
	 * The only source of the current time. Its zone is the one business dates use. It counts in microseconds, as the
	 * database does, so a time is the same before and after it is saved.
	 */
	@Bean
	Clock clock(AppProperties properties) {
		return Clock.tick(Clock.system(properties.businessZone()), Duration.ofNanos(1_000));
	}

}
