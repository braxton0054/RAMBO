package com.example.rambo.guardians;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.rambo.shared.ApiException;
import com.example.rambo.shared.AuditLogger;
import com.example.rambo.tenant.SchoolAccessService.SchoolContext;
import com.example.rambo.tenant.TenantDatabase;

@Service
public class GuardiansService {

	private final JdbcTemplate jdbcTemplate;
	private final TenantDatabase tenantDatabase;
	private final AuditLogger auditLogger;

	public GuardiansService(JdbcTemplate jdbcTemplate, TenantDatabase tenantDatabase, AuditLogger auditLogger) {
		this.jdbcTemplate = jdbcTemplate;
		this.tenantDatabase = tenantDatabase;
		this.auditLogger = auditLogger;
	}

	public List<GuardianView> guardians(SchoolContext context) {
		return tenantDatabase.inTenant(context.schoolId(), () -> {
			List<LinkedLearner> links = jdbcTemplate.query(
					"""
					select lg.guardian_id, lg.learner_id, lg.relationship, lg.is_primary, lg.can_pickup,
					       l.admission_number, l.first_name, l.last_name
					from learner_guardians lg
					join learners l on l.id = lg.learner_id
					order by l.first_name, l.last_name
					""",
					(rs, rowNum) -> new LinkedLearner(
							rs.getObject("guardian_id", UUID.class),
							rs.getObject("learner_id", UUID.class),
							rs.getString("admission_number"),
							rs.getString("first_name") + " " + rs.getString("last_name"),
							rs.getString("relationship"),
							rs.getBoolean("is_primary"),
							rs.getBoolean("can_pickup")));
			Map<UUID, List<LinkedLearner>> linksByGuardian = new LinkedHashMap<>();
			links.forEach(link -> linksByGuardian.computeIfAbsent(link.guardianId(), key -> new ArrayList<>()).add(link));
			return jdbcTemplate.query(
					"""
					select id, first_name, last_name, phone, email, relationship
					from guardians order by last_name, first_name
					""",
					(rs, rowNum) -> new GuardianView(
							rs.getObject("id", UUID.class),
							rs.getString("first_name"),
							rs.getString("last_name"),
							rs.getString("phone"),
							rs.getString("email"),
							rs.getString("relationship"),
							linksByGuardian.getOrDefault(rs.getObject("id", UUID.class), List.of())));
		});
	}

	@Transactional
	public GuardianView createGuardian(SchoolContext context, CreateGuardianCommand command) {
		requireManager(context);
		GuardianView guardian = tenantDatabase.inTenant(context.schoolId(), () -> jdbcTemplate.queryForObject(
				"""
				insert into guardians (school_id, first_name, last_name, phone, email, relationship)
				values (?, ?, ?, ?, ?, ?)
				returning id, first_name, last_name, phone, email, relationship
				""",
				(rs, rowNum) -> new GuardianView(
						rs.getObject("id", UUID.class),
						rs.getString("first_name"),
						rs.getString("last_name"),
						rs.getString("phone"),
						rs.getString("email"),
						rs.getString("relationship"),
						List.of()),
				context.schoolId(),
				command.firstName().trim(),
				command.lastName().trim(),
				blankToNull(command.phone()),
				blankToNull(command.email()),
				command.relationship()));
		auditLogger.log(context.principal().userId(), context.schoolId(), "GUARDIAN_CREATED", "guardian",
				guardian.id().toString());
		return guardian;
	}

	@Transactional
	public LinkedLearner linkLearner(SchoolContext context, UUID learnerId, LinkGuardianCommand command) {
		requireManager(context);
		LinkedLearner link = tenantDatabase.inTenant(context.schoolId(), () -> {
			Integer learnerExists = jdbcTemplate.queryForObject(
					"select count(*) from learners where id = ?",
					Integer.class,
					learnerId);
			if (learnerExists == null || learnerExists == 0) {
				throw ApiException.notFound("LEARNER_NOT_FOUND", "Learner not found.");
			}
			List<String> guardianName = jdbcTemplate.query(
					"select first_name, last_name from guardians where id = ?",
					(rs, rowNum) -> rs.getString("first_name") + " " + rs.getString("last_name"),
					command.guardianId());
			if (guardianName.isEmpty()) {
				throw ApiException.notFound("GUARDIAN_NOT_FOUND", "Guardian not found.");
			}
			Integer existing = jdbcTemplate.queryForObject(
					"select count(*) from learner_guardians where learner_id = ? and guardian_id = ?",
					Integer.class,
					learnerId,
					command.guardianId());
			if (existing != null && existing > 0) {
				throw ApiException.conflict("ALREADY_LINKED", "That guardian is already linked to this learner.");
			}
			if (command.isPrimary()) {
				jdbcTemplate.update(
						"update learner_guardians set is_primary = false where learner_id = ?",
						learnerId);
			}
			return jdbcTemplate.queryForObject(
					"""
					insert into learner_guardians (school_id, learner_id, guardian_id, relationship, is_primary, can_pickup)
					values (?, ?, ?, ?, ?, ?)
					returning id, learner_id, guardian_id, relationship, is_primary, can_pickup
					""",
					(rs, rowNum) -> new LinkedLearner(
							rs.getObject("guardian_id", UUID.class),
							rs.getObject("learner_id", UUID.class),
							null,
							guardianName.getFirst(),
							rs.getString("relationship"),
							rs.getBoolean("is_primary"),
							rs.getBoolean("can_pickup")),
					context.schoolId(),
					learnerId,
					command.guardianId(),
					command.relationship(),
					command.isPrimary(),
					command.canPickup());
		});
		auditLogger.log(context.principal().userId(), context.schoolId(), "GUARDIAN_LINKED", "learner",
				learnerId.toString());
		return link;
	}

	private static void requireManager(SchoolContext context) {
		if (!context.hasAnyRole("SCHOOL_ADMIN")) {
			throw ApiException.forbidden("PERMISSION_DENIED", "Only school administrators can manage guardians.");
		}
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

	public record CreateGuardianCommand(String firstName, String lastName, String phone, String email,
			String relationship) {
	}

	public record LinkGuardianCommand(UUID guardianId, String relationship, boolean isPrimary, boolean canPickup) {
	}

	public record GuardianView(UUID id, String firstName, String lastName, String phone, String email,
			String relationship, List<LinkedLearner> learners) {
	}

	public record LinkedLearner(UUID guardianId, UUID learnerId, String admissionNumber, String learnerName,
			String relationship, boolean isPrimary, boolean canPickup) {
	}

}
