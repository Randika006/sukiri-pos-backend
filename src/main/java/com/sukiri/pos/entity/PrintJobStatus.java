package com.sukiri.pos.entity;

/** Failed means not confirmed: the ticket may still have printed, so it is never sent again by itself. */
public enum PrintJobStatus {

	PENDING, SENDING, PRINTED, FAILED

}
