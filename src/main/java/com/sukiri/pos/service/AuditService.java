package com.sukiri.pos.service;

import com.sukiri.pos.entity.AuditAction;

public interface AuditService {

	/**
	 * Records a change by the logged-in user, in the same transaction as the change.
	 * @param before the record as a response DTO, or null
	 * @param after the record as a response DTO, or null
	 */
	void record(AuditAction action, Long entityId, Object before, Object after);

}
