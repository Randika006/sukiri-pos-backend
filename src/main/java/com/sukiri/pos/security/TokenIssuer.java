package com.sukiri.pos.security;

import com.sukiri.pos.config.AppProperties;
import com.sukiri.pos.entity.RefreshToken;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

@Component
public class TokenIssuer {

	private static final int REFRESH_TOKEN_BYTES = 32;

	private final SecureRandom random = new SecureRandom();

	private final JwtEncoder encoder;

	private final AppProperties.Security settings;

	private final Clock clock;

	TokenIssuer(JwtEncoder encoder, AppProperties properties, Clock clock) {
		this.encoder = encoder;
		this.settings = properties.security();
		this.clock = clock;
	}

	/** Holds the id of the login and nothing about the user, whose role is read on each request. */
	public String accessToken(RefreshToken login) {
		Instant now = clock.instant();
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.id(login.getId().toString())
			.issuedAt(now)
			.expiresAt(now.plus(settings.accessTokenLifetime()))
			.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
	}

	public String newRefreshToken() {
		byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
		random.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	/** The token is long and random, so a fast hash is enough. */
	public static String hash(String refreshToken) {
		try {
			return HexFormat.of()
				.formatHex(MessageDigest.getInstance("SHA-256").digest(refreshToken.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException(exception);
		}
	}

}
