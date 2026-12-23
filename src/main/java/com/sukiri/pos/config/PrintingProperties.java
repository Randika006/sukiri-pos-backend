package com.sukiri.pos.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** @param width characters on one line: 48 on most 80 mm printers */
@Validated
@ConfigurationProperties("app.printing")
public record PrintingProperties(@NotNull Mode mode, String kitchenHost, String billHost, @Min(1) int port,
		@Min(32) int width, @NotNull Duration timeout) {

	public enum Mode {

		LOG, NETWORK

	}

}
