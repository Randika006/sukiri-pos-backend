package com.sukiri.pos.config;

import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class WebConfig {

	/**
	 * Spring Security applies these rules before anything else. Its refusals therefore carry the CORS headers too, and
	 * the browser can read them.
	 */
	@Bean
	UrlBasedCorsConfigurationSource corsConfigurationSource(AppProperties properties) {
		CorsConfiguration rules = new CorsConfiguration();
		rules.setAllowedOrigins(properties.cors().allowedOrigins());
		rules.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
		rules.setAllowedHeaders(List.of("Authorization", "Content-Type"));
		rules.setAllowCredentials(true);
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/api/**", rules);
		return source;
	}

}
