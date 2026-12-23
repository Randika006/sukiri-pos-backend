package com.sukiri.pos.demo;

import java.time.Clock;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile(DemoConfig.PROFILE)
class DemoConfig {

	/** Never on the hotel server, even if someone turns the demo profile on there. */
	static final String PROFILE = "demo & !prod";

	@Bean
	@Primary
	DemoClock demoClock(@Qualifier("clock") Clock clock) {
		return new DemoClock(clock);
	}

}
