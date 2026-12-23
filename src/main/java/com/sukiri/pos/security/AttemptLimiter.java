package com.sukiri.pos.security;

import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Five failed passwords for a username from one device block that pair for five minutes. Kept in memory, because there
 * is one server and a restart is rare.
 */
@Component
public class AttemptLimiter {

	private static final int MAX_FAILURES = 5;

	private static final Duration BLOCK = Duration.ofMinutes(5);

	private record Key(String username, String device) {
	}

	private record Attempts(int count, Instant last) {

		boolean isOver(Instant now) {
			return !now.isBefore(last.plus(BLOCK));
		}

	}

	private final Map<Key, Attempts> attempts = new ConcurrentHashMap<>();

	private final Clock clock;

	AttemptLimiter(Clock clock) {
		this.clock = clock;
	}

	/** Counts the attempt before the password is checked, so that many sent together cannot slip through. */
	public void begin(String username, String device) {
		Instant now = clock.instant();
		attempts.values().removeIf(earlier -> earlier.isOver(now));
		attempts.compute(key(username, device), (key, earlier) -> {
			if (earlier == null) {
				return new Attempts(1, now);
			}
			if (earlier.count() >= MAX_FAILURES) {
				throw new ApiException(ErrorCode.TOO_MANY_ATTEMPTS,
						"Too many wrong passwords. Wait five minutes, then try again.");
			}
			return new Attempts(earlier.count() + 1, now);
		});
	}

	public void succeeded(String username, String device) {
		attempts.remove(key(username, device));
	}

	private static Key key(String username, String device) {
		return new Key(normalise(username), device);
	}

	/** Usernames that are equal after this are the same user, and share their attempts. */
	static String normalise(String username) {
		return username.toLowerCase(Locale.ROOT);
	}

}
