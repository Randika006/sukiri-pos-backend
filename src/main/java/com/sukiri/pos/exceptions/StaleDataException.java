package com.sukiri.pos.exceptions;

import com.sukiri.pos.entity.EditableEntity;

public class StaleDataException extends ApiException {

	static final String MESSAGE = "Someone else changed this record. Reload it and make your change again.";

	private StaleDataException() {
		super(ErrorCode.STALE_DATA, MESSAGE);
	}

	/** Refuses a change made from an old copy of something without a version of its own. */
	public static void checkSame(boolean same) {
		if (!same) {
			throw new StaleDataException();
		}
	}

	/** Refuses a change made from an old copy of the record. */
	public static void check(EditableEntity current, long versionSeenByUser) {
		if (current.getVersion() != versionSeenByUser) {
			throw new StaleDataException();
		}
	}

}
