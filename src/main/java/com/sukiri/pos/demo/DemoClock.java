package com.sukiri.pos.demo;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

/** The real time, except in the thread that adds sample sales, which can go back to an earlier day. */
class DemoClock extends Clock {

	private final Clock real;

	private final ThreadLocal<Instant> set = new ThreadLocal<>();

	DemoClock(Clock real) {
		this.real = real;
	}

	void set(Instant instant) {
		set.set(instant);
	}

	void useRealTime() {
		set.remove();
	}

	@Override
	public Instant instant() {
		Instant instant = set.get();
		return instant == null ? real.instant() : instant;
	}

	@Override
	public ZoneId getZone() {
		return real.getZone();
	}

	@Override
	public Clock withZone(ZoneId zone) {
		throw new UnsupportedOperationException();
	}

}
