package com.sukiri.pos.security;

import com.sukiri.pos.entity.RefreshToken;
import com.sukiri.pos.repo.RefreshTokenRepository;
import java.time.Clock;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

/**
 * Looks up the login behind an access token on every request. Logging out, deactivating a user or changing their role
 * therefore works at once. Not a bean, because Spring MVC would also try to use it for request parameters.
 */
public class LoginAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

	private final RefreshTokenRepository logins;

	private final Clock clock;

	public LoginAuthenticationConverter(RefreshTokenRepository logins, Clock clock) {
		this.logins = logins;
		this.clock = clock;
	}

	@Override
	public AbstractAuthenticationToken convert(Jwt token) {
		return logins.findValid(Long.valueOf(token.getId()), clock.instant())
			.map(RefreshToken::getUser)
			.map(CurrentUser::authenticationOf)
			.orElseThrow(() -> new InvalidBearerTokenException("The login has ended."));
	}

}
