package com.sukiri.pos.config;

import java.math.BigDecimal;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.module.SimpleModule;

@Configuration
public class JacksonConfig {

	/** Sends money, rates and quantities as strings, because JavaScript numbers are floating point. */
	@Bean
	JacksonModule decimalAsStringModule() {
		return new SimpleModule("decimal-as-string").addSerializer(BigDecimal.class, new ValueSerializer<BigDecimal>() {
			@Override
			public void serialize(BigDecimal value, JsonGenerator generator, SerializationContext context) {
				generator.writeString(value.toPlainString());
			}
		});
	}

}
