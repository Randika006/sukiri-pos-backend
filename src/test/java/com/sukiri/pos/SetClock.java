package com.sukiri.pos;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** A clock in Sri Lanka that tests set. Import {@link Configuration} to use it. */
public class SetClock extends Clock {

	private Instant now = Instant.parse("2026-12-23T06:00:00Z");

	@TestConfiguration
	public static class Configuration {

		@Bean
		@Primary
		SetClock setClock() {
			return new SetClock();
		}

	}

	public void set(String instant) {
		now = Instant.parse(instant);
	}

	@Override
	public Instant instant() {
		return now;
	}

	@Override
	public ZoneId getZone() {
		return ZoneId.of("Asia/Colombo");
	}

	@Override
	public Clock withZone(ZoneId zone) {
		throw new UnsupportedOperationException();
	}

}
