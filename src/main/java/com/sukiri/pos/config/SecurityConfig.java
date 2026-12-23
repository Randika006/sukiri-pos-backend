package com.sukiri.pos.config;

import static org.springframework.security.config.Customizer.withDefaults;

import com.sukiri.pos.entity.Role;
import com.sukiri.pos.repo.RefreshTokenRepository;
import com.sukiri.pos.security.LoginAuthenticationConverter;
import com.sukiri.pos.security.SecurityProblemHandler;
import jakarta.servlet.DispatcherType;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

	private static final int MIN_SECRET_BYTES = 32;

	/**
	 * CSRF tokens are not needed: requests are authorised by a header, and the only cookie is SameSite=Strict and limited
	 * to /api/auth.
	 */
	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityProblemHandler problems,
			RefreshTokenRepository logins, Clock clock) throws Exception {
		return http.cors(withDefaults())
			.csrf(AbstractHttpConfigurer::disable)
			.logout(AbstractHttpConfigurer::disable)
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(requests -> requests.dispatcherTypeMatchers(DispatcherType.ERROR)
				.permitAll()
				.requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/refresh", "/api/auth/logout")
				.permitAll()
				// Photos on the menu
				.requestMatchers(HttpMethod.GET, "/api/item-images/*")
				.permitAll()
				.requestMatchers("/api/auth/**")
				.authenticated()
				// A user who must change their password has no role yet, so this keeps them out.
				.anyRequest()
				.hasAnyRole(Role.ADMIN.name(), Role.CASHIER.name()))
			.oauth2ResourceServer(server -> server
				.jwt(jwt -> jwt.jwtAuthenticationConverter(new LoginAuthenticationConverter(logins, clock)))
				.authenticationEntryPoint(problems)
				.accessDeniedHandler(problems))
			.exceptionHandling(errors -> errors.authenticationEntryPoint(problems).accessDeniedHandler(problems))
			.build();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	JwtEncoder jwtEncoder(AppProperties properties) {
		return NimbusJwtEncoder.withSecretKey(signingKey(properties)).algorithm(MacAlgorithm.HS256).build();
	}

	@Bean
	JwtDecoder jwtDecoder(AppProperties properties, Clock clock) {
		// This server also issues the tokens, so no allowance for clock differences is needed.
		JwtTimestampValidator expiry = new JwtTimestampValidator(Duration.ZERO);
		expiry.setClock(clock);
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(signingKey(properties))
			.macAlgorithm(MacAlgorithm.HS256)
			.build();
		decoder.setJwtValidator(expiry);
		return decoder;
	}

	private static SecretKey signingKey(AppProperties properties) {
		byte[] secret;
		try {
			secret = Base64.getDecoder().decode(properties.security().jwtSecret().strip());
		}
		catch (IllegalArgumentException exception) {
			throw new IllegalStateException("JWT_SECRET is not valid Base64.");
		}
		if (secret.length < MIN_SECRET_BYTES) {
			throw new IllegalStateException("JWT_SECRET must be Base64 text of at least 32 random bytes.");
		}
		return new SecretKeySpec(secret, "HmacSHA256");
	}

}
