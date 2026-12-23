package com.sukiri.pos.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.time.ZoneId;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app")
public record AppProperties(@NotNull ZoneId businessZone, @NotNull @Valid Cors cors, @NotNull @Valid Security security,
		@NotNull BootstrapAdmin bootstrapAdmin) {

	public record Cors(@NotEmpty List<String> allowedOrigins) {
	}

	/** @param jwtSecret Base64 text of at least 32 random bytes */
	public record Security(@NotBlank String jwtSecret, @NotNull Duration accessTokenLifetime,
			@NotNull Duration refreshTokenLifetime) {
	}

	/** Used once, when there are no users. May be blank after that. */
	public record BootstrapAdmin(String username, String password) {
	}

}
