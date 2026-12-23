package com.sukiri.pos.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.ZoneId;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app")
public record AppProperties(@NotNull ZoneId businessZone, @NotNull @Valid Cors cors) {

	public record Cors(@NotEmpty List<String> allowedOrigins) {
	}

}
