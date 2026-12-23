package com.sukiri.pos.service.impl;

import com.sukiri.pos.entity.AuditAction;
import com.sukiri.pos.entity.AuditLog;
import com.sukiri.pos.repo.AuditLogRepository;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.security.CurrentUser;
import com.sukiri.pos.service.AuditService;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
class AuditServiceImpl implements AuditService {

	private final AuditLogRepository entries;

	private final UserRepository users;

	private final JsonMapper json;

	private final Clock clock;

	AuditServiceImpl(AuditLogRepository entries, UserRepository users, JsonMapper json, Clock clock) {
		this.entries = entries;
		this.users = users;
		this.json = json;
		this.clock = clock;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void record(AuditAction action, Long entityId, Object before, Object after) {
		entries.save(new AuditLog(users.getReferenceById(CurrentUser.get().id()), action, entityId, toJson(before),
				toJson(after), clock.instant()));
	}

	private String toJson(Object value) {
		return value == null ? null : json.writeValueAsString(value);
	}

}
