package com.example.rambo.shared;

import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class AuditLogger {

	private final JdbcTemplate jdbcTemplate;

	public AuditLogger(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public void log(UUID actorUserId, UUID schoolId, String action, String entityType, String entityId) {
		jdbcTemplate.update(
				"insert into audit_logs (actor_user_id, school_id, action, entity_type, entity_id) values (?, ?, ?, ?, ?)",
				actorUserId,
				schoolId,
				action,
				entityType,
				entityId);
	}

}
