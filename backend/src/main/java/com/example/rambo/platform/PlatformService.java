package com.example.rambo.platform;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.rambo.shared.ApiException;
import com.example.rambo.shared.AuditLogger;
import com.example.rambo.tenant.TenantDatabase;

@Service
public class PlatformService {

	private final JdbcTemplate jdbcTemplate;
	private final TenantDatabase tenantDatabase;
	private final AuditLogger auditLogger;

	public PlatformService(JdbcTemplate jdbcTemplate, TenantDatabase tenantDatabase, AuditLogger auditLogger) {
		this.jdbcTemplate = jdbcTemplate;
		this.tenantDatabase = tenantDatabase;
		this.auditLogger = auditLogger;
	}

	public PlatformSummaryView summary() {
		Map<String, Long> byStatus = new LinkedHashMap<>();
		jdbcTemplate.query(
				"select status, count(*) as total from schools group by status order by status",
				rs -> {
					byStatus.put(rs.getString("status"), rs.getLong("total"));
				});
		long total = byStatus.values().stream().mapToLong(Long::longValue).sum();
		return new PlatformSummaryView(
				byStatus,
				total,
				byStatus.getOrDefault("PENDING", 0L),
				byStatus.getOrDefault("TRIAL", 0L),
				byStatus.getOrDefault("ACTIVE", 0L),
				byStatus.getOrDefault("SUSPENDED", 0L));
	}

	public List<SchoolAdminView> schools(String statusFilter) {
		String normalized = statusFilter == null || statusFilter.isBlank() ? null : statusFilter.trim().toUpperCase();
		if (normalized != null && !List.of("PENDING", "TRIAL", "ACTIVE", "RESTRICTED", "SUSPENDED", "ARCHIVED",
				"REJECTED").contains(normalized)) {
			throw ApiException.badRequest("INVALID_STATUS", "Unknown school status filter.");
		}
		String sql = """
				select s.id, s.slug, s.name, s.status, s.email, s.phone, s.county, s.contact_person,
				       s.registration_number, s.branding_color, s.logo_url, s.public_about,
				       s.trial_started_at, s.trial_ends_at, s.approved_at, s.created_at,
				       sub.plan_code, sub.status as subscription_status, sub.current_period_end
				from schools s
				left join lateral (
				    select plan_code, status, current_period_end
				    from school_subscriptions
				    where school_id = s.id
				    order by created_at desc
				    limit 1
				) sub on true
				""";
		if (normalized == null) {
			return jdbcTemplate.query(sql + " order by s.created_at desc", (rs, rowNum) -> mapSchool(rs));
		}
		return jdbcTemplate.query(sql + " where s.status = ? order by s.created_at desc",
				(rs, rowNum) -> mapSchool(rs),
				normalized);
	}

	public SchoolAdminView school(UUID schoolId) {
		List<SchoolAdminView> schools = jdbcTemplate.query(
				"""
				select s.id, s.slug, s.name, s.status, s.email, s.phone, s.county, s.contact_person,
				       s.registration_number, s.branding_color, s.logo_url, s.public_about,
				       s.trial_started_at, s.trial_ends_at, s.approved_at, s.created_at,
				       sub.plan_code, sub.status as subscription_status, sub.current_period_end
				from schools s
				left join lateral (
				    select plan_code, status, current_period_end
				    from school_subscriptions
				    where school_id = s.id
				    order by created_at desc
				    limit 1
				) sub on true
				where s.id = ?
				""",
				(rs, rowNum) -> mapSchool(rs),
				schoolId);
		return schools.stream().findFirst()
				.orElseThrow(() -> ApiException.notFound("SCHOOL_NOT_FOUND", "School not found."));
	}

	@Transactional
	public SchoolAdminView approve(UUID schoolId, String planCode, UUID actorUserId) {
		SchoolStatusRow school = requireSchool(schoolId);
		if (!"PENDING".equals(school.status())) {
			throw ApiException.conflict("INVALID_STATE", "Only pending school registrations can be approved.");
		}
		Integer activePlan = jdbcTemplate.queryForObject(
				"select count(*) from plans where code = ? and active = true",
				Integer.class,
				planCode);
		if (activePlan == null || activePlan == 0) {
			throw ApiException.badRequest("INVALID_PLAN", "Select a valid subscription plan.");
		}

		OffsetDateTime trialEndsAt = jdbcTemplate.queryForObject(
				"""
				update schools
				set status = 'TRIAL', trial_started_at = now(), trial_ends_at = now() + interval '3 months',
				    approved_at = now(), updated_at = now()
				where id = ?
				returning trial_ends_at
				""",
				OffsetDateTime.class,
				schoolId);
		tenantDatabase.inTenant(schoolId, () -> jdbcTemplate.update(
				"update school_memberships set status = 'ACTIVE', updated_at = now() where school_id = ? and status = 'INVITED'",
				schoolId));
		jdbcTemplate.update(
				"""
				insert into school_subscriptions (school_id, plan_code, status, started_at, current_period_end)
				values (?, ?, 'TRIAL', now(), ?)
				""",
				schoolId,
				planCode,
				trialEndsAt);
		auditLogger.log(actorUserId, schoolId, "SCHOOL_APPROVED", "school", schoolId.toString());
		return school(schoolId);
	}

	@Transactional
	public SchoolAdminView reject(UUID schoolId, UUID actorUserId) {
		SchoolStatusRow school = requireSchool(schoolId);
		if (!"PENDING".equals(school.status())) {
			throw ApiException.conflict("INVALID_STATE", "Only pending school registrations can be rejected.");
		}
		jdbcTemplate.update(
				"update schools set status = 'REJECTED', updated_at = now() where id = ?",
				schoolId);
		tenantDatabase.inTenant(schoolId, () -> jdbcTemplate.update(
				"update school_memberships set status = 'DEACTIVATED', updated_at = now() where school_id = ?",
				schoolId));
		auditLogger.log(actorUserId, schoolId, "SCHOOL_REGISTRATION_REJECTED", "school", schoolId.toString());
		return school(schoolId);
	}

	@Transactional
	public SchoolAdminView suspend(UUID schoolId, UUID actorUserId) {
		SchoolStatusRow school = requireSchool(schoolId);
		if (!List.of("TRIAL", "ACTIVE", "RESTRICTED").contains(school.status())) {
			throw ApiException.conflict("INVALID_STATE", "This school cannot be suspended from its current status.");
		}
		jdbcTemplate.update(
				"update schools set status = 'SUSPENDED', updated_at = now() where id = ?",
				schoolId);
		jdbcTemplate.update(
				"update school_subscriptions set status = 'SUSPENDED', updated_at = now() where school_id = ? and status in ('TRIAL', 'ACTIVE')",
				schoolId);
		auditLogger.log(actorUserId, schoolId, "SCHOOL_SUSPENDED", "school", schoolId.toString());
		return school(schoolId);
	}

	@Transactional
	public SchoolAdminView reactivate(UUID schoolId, UUID actorUserId) {
		SchoolStatusRow school = requireSchool(schoolId);
		if (!List.of("SUSPENDED", "RESTRICTED").contains(school.status())) {
			throw ApiException.conflict("INVALID_STATE", "Only suspended or restricted schools can be reactivated.");
		}
		jdbcTemplate.update(
				"update schools set status = 'ACTIVE', updated_at = now() where id = ?",
				schoolId);
		int updated = jdbcTemplate.update(
				"""
				update school_subscriptions
				set status = 'ACTIVE',
				    current_period_end = greatest(current_period_end, now() + interval '1 month'),
				    updated_at = now()
				where school_id = ? and status in ('TRIAL', 'SUSPENDED', 'ACTIVE', 'EXPIRED')
				""",
				schoolId);
		if (updated == 0) {
			throw ApiException.conflict("NO_SUBSCRIPTION", "This school has no subscription to reactivate.");
		}
		auditLogger.log(actorUserId, schoolId, "SCHOOL_REACTIVATED", "school", schoolId.toString());
		return school(schoolId);
	}

	public List<PlanAdminView> plans() {
		return jdbcTemplate.query(
				"""
				select code, name, description, monthly_price_kes, quarterly_price_kes, annual_price_kes,
				       active, sort_order
				from plans
				order by sort_order, code
				""",
				(rs, rowNum) -> mapPlan(rs));
	}

	@Transactional
	public PlanAdminView createPlan(CreatePlanCommand command, UUID actorUserId) {
		String code = normalizePlanCode(command.code());
		Integer exists = jdbcTemplate.queryForObject(
				"select count(*) from plans where code = ?",
				Integer.class,
				code);
		if (exists != null && exists > 0) {
			throw ApiException.conflict("PLAN_EXISTS", "A plan with that code already exists.");
		}
		validatePrices(command.monthlyPriceKes(), command.quarterlyPriceKes(), command.annualPriceKes());
		PlanAdminView plan = jdbcTemplate.queryForObject(
				"""
				insert into plans (code, name, description, monthly_price_kes, quarterly_price_kes,
				                   annual_price_kes, active, sort_order)
				values (?, ?, ?, ?, ?, ?, ?, ?)
				returning code, name, description, monthly_price_kes, quarterly_price_kes, annual_price_kes,
				          active, sort_order
				""",
				(rs, rowNum) -> mapPlan(rs),
				code,
				command.name().trim(),
				command.description().trim(),
				command.monthlyPriceKes(),
				command.quarterlyPriceKes(),
				command.annualPriceKes(),
				command.active(),
				command.sortOrder());
		auditLogger.log(actorUserId, null, "PLAN_CREATED", "plan", code);
		return plan;
	}

	@Transactional
	public PlanAdminView updatePlan(String code, UpdatePlanCommand command, UUID actorUserId) {
		String normalized = normalizePlanCode(code);
		validatePrices(command.monthlyPriceKes(), command.quarterlyPriceKes(), command.annualPriceKes());
		int updated = jdbcTemplate.update(
				"""
				update plans
				set name = ?, description = ?, monthly_price_kes = ?, quarterly_price_kes = ?,
				    annual_price_kes = ?, active = ?, sort_order = ?
				where code = ?
				""",
				command.name().trim(),
				command.description().trim(),
				command.monthlyPriceKes(),
				command.quarterlyPriceKes(),
				command.annualPriceKes(),
				command.active(),
				command.sortOrder(),
				normalized);
		if (updated == 0) {
			throw ApiException.notFound("PLAN_NOT_FOUND", "Plan not found.");
		}
		auditLogger.log(actorUserId, null, "PLAN_UPDATED", "plan", normalized);
		return plans().stream()
				.filter(plan -> plan.code().equals(normalized))
				.findFirst()
				.orElseThrow(() -> ApiException.notFound("PLAN_NOT_FOUND", "Plan not found."));
	}

	private static String normalizePlanCode(String code) {
		String normalized = code == null ? "" : code.trim().toUpperCase(java.util.Locale.ROOT);
		if (!normalized.matches("^[A-Z0-9_]{2,30}$")) {
			throw ApiException.badRequest("INVALID_PLAN_CODE",
					"Plan code must be 2-30 characters using letters, numbers or underscores.");
		}
		return normalized;
	}

	private static void validatePrices(BigDecimal monthly, BigDecimal quarterly, BigDecimal annual) {
		if (monthly == null || quarterly == null || annual == null) {
			throw ApiException.badRequest("INVALID_PRICE", "Monthly, quarterly and annual prices are required.");
		}
		if (monthly.signum() < 0 || quarterly.signum() < 0 || annual.signum() < 0) {
			throw ApiException.badRequest("INVALID_PRICE", "Plan prices cannot be negative.");
		}
	}

	private static PlanAdminView mapPlan(ResultSet rs) throws SQLException {
		return new PlanAdminView(
				rs.getString("code"),
				rs.getString("name"),
				rs.getString("description"),
				rs.getBigDecimal("monthly_price_kes"),
				rs.getBigDecimal("quarterly_price_kes"),
				rs.getBigDecimal("annual_price_kes"),
				rs.getBoolean("active"),
				rs.getInt("sort_order"));
	}

	private SchoolStatusRow requireSchool(UUID schoolId) {
		List<SchoolStatusRow> schools = jdbcTemplate.query(
				"select id, status from schools where id = ?",
				(rs, rowNum) -> new SchoolStatusRow(rs.getObject("id", UUID.class), rs.getString("status")),
				schoolId);
		return schools.stream().findFirst()
				.orElseThrow(() -> ApiException.notFound("SCHOOL_NOT_FOUND", "School not found."));
	}

	private static SchoolAdminView mapSchool(ResultSet rs) throws SQLException {
		return new SchoolAdminView(
				rs.getObject("id", UUID.class),
				rs.getString("slug"),
				rs.getString("name"),
				rs.getString("status"),
				rs.getString("email"),
				rs.getString("phone"),
				rs.getString("county"),
				rs.getString("contact_person"),
				rs.getString("registration_number"),
				rs.getString("branding_color"),
				rs.getString("logo_url"),
				rs.getString("public_about"),
				toInstant(rs.getObject("trial_started_at", OffsetDateTime.class)),
				toInstant(rs.getObject("trial_ends_at", OffsetDateTime.class)),
				toInstant(rs.getObject("approved_at", OffsetDateTime.class)),
				toInstant(rs.getObject("created_at", OffsetDateTime.class)),
				rs.getString("plan_code"),
				rs.getString("subscription_status"),
				toInstant(rs.getObject("current_period_end", OffsetDateTime.class)));
	}

	private static Instant toInstant(OffsetDateTime value) {
		return value == null ? null : value.toInstant();
	}

	private record SchoolStatusRow(UUID id, String status) {
	}

	public record PlatformSummaryView(Map<String, Long> schoolsByStatus, long totalSchools, long pendingApprovals,
			long activeTrials, long activeSchools, long suspendedSchools) {
	}

	public record SchoolAdminView(
			UUID id,
			String slug,
			String name,
			String status,
			String email,
			String phone,
			String county,
			String contactPerson,
			String registrationNumber,
			String brandingColor,
			String logoUrl,
			String publicAbout,
			Instant trialStartedAt,
			Instant trialEndsAt,
			Instant approvedAt,
			Instant createdAt,
			String planCode,
			String subscriptionStatus,
			Instant currentPeriodEnd) {
	}

	public record PlanAmounts(BigDecimal monthly, BigDecimal quarterly, BigDecimal annual) {
	}

	public record CreatePlanCommand(String code, String name, String description, BigDecimal monthlyPriceKes,
			BigDecimal quarterlyPriceKes, BigDecimal annualPriceKes, boolean active, int sortOrder) {
	}

	public record UpdatePlanCommand(String name, String description, BigDecimal monthlyPriceKes,
			BigDecimal quarterlyPriceKes, BigDecimal annualPriceKes, boolean active, int sortOrder) {
	}

	public record PlanAdminView(String code, String name, String description, BigDecimal monthlyPriceKes,
			BigDecimal quarterlyPriceKes, BigDecimal annualPriceKes, boolean active, int sortOrder) {
	}

}
