package com.example.rambo.tenant;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.rambo.auth.AuthPrincipal;
import com.example.rambo.shared.ApiException;
import com.example.rambo.shared.AuditLogger;
import com.example.rambo.tenant.SchoolAccessService.SchoolContext;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/school")
public class SchoolController {

	private final JdbcTemplate jdbcTemplate;
	private final TenantDatabase tenantDatabase;
	private final SchoolAccessService schoolAccessService;
	private final AuditLogger auditLogger;

	public SchoolController(JdbcTemplate jdbcTemplate, TenantDatabase tenantDatabase,
			SchoolAccessService schoolAccessService, AuditLogger auditLogger) {
		this.jdbcTemplate = jdbcTemplate;
		this.tenantDatabase = tenantDatabase;
		this.schoolAccessService = schoolAccessService;
		this.auditLogger = auditLogger;
	}

	@GetMapping
	public SchoolMeView school(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader) {
		SchoolContext context = schoolAccessService.resolve(principal, schoolHeader);
		List<SchoolMeView> schools = jdbcTemplate.query(
				"""
				select s.id, s.slug, s.name, s.status, s.email, s.phone, s.county, s.contact_person,
				       s.branding_color, s.logo_url, s.public_about, s.trial_ends_at,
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
				(rs, rowNum) -> new SchoolMeView(
						rs.getObject("id", UUID.class),
						rs.getString("slug"),
						rs.getString("name"),
						rs.getString("status"),
						rs.getString("email"),
						rs.getString("phone"),
						rs.getString("county"),
						rs.getString("contact_person"),
						rs.getString("branding_color"),
						rs.getString("logo_url"),
						rs.getString("public_about"),
						toInstant(rs.getObject("trial_ends_at", OffsetDateTime.class)),
						rs.getString("plan_code"),
						rs.getString("subscription_status"),
						toInstant(rs.getObject("current_period_end", OffsetDateTime.class))),
				context.schoolId());
		SchoolMeView school = schools.stream().findFirst()
				.orElseThrow(() -> ApiException.notFound("SCHOOL_NOT_FOUND", "School not found."));
		return new SchoolMeView(
				school.id(), school.slug(), school.name(), school.status(), school.email(), school.phone(),
				school.county(), school.contactPerson(), school.brandingColor(), school.logoUrl(),
				school.publicAbout(), school.trialEndsAt(), school.planCode(), school.subscriptionStatus(),
				school.currentPeriodEnd());
	}

	@GetMapping("/dashboard")
	public DashboardView dashboard(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader) {
		SchoolContext context = schoolAccessService.resolve(principal, schoolHeader);
		return tenantDatabase.inTenant(context.schoolId(), () -> {
			Integer learners = jdbcTemplate.queryForObject(
					"select count(*) from learners where status = 'ACTIVE'", Integer.class);
			Integer team = jdbcTemplate.queryForObject(
					"select count(*) from school_memberships where status = 'ACTIVE'", Integer.class);
			return new DashboardView(
					context.schoolId(),
					context.schoolName(),
					context.schoolSlug(),
					context.schoolStatus(),
					context.roleCode(),
					learners == null ? 0 : learners,
					team == null ? 0 : team);
		});
	}

	@GetMapping("/learners")
	public List<LearnerView> learners(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader) {
		SchoolContext context = schoolAccessService.resolve(principal, schoolHeader);
		return tenantDatabase.inTenant(context.schoolId(), () -> jdbcTemplate.query(
				"""
				select id, admission_number, first_name, last_name, status, version, created_at, updated_at
				from learners order by created_at desc
				""",
				(rs, rowNum) -> mapLearner(rs)));
	}

	@PostMapping("/learners")
	public LearnerView createLearner(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@Valid @RequestBody CreateLearnerRequest request) {
		SchoolContext context = schoolAccessService.resolve(principal, schoolHeader);
		if (!context.hasAnyRole("SCHOOL_ADMIN", "TEACHER")) {
			throw ApiException.forbidden("PERMISSION_DENIED", "Only school administrators and teachers can add learners.");
		}
		LearnerView learner = tenantDatabase.inTenant(context.schoolId(), () -> jdbcTemplate.queryForObject(
				"""
				insert into learners (school_id, admission_number, first_name, last_name)
				values (?, ?, ?, ?)
				returning id, admission_number, first_name, last_name, status, version, created_at, updated_at
				""",
				(rs, rowNum) -> mapLearner(rs),
				context.schoolId(),
				request.admissionNumber().trim(),
				request.firstName().trim(),
				request.lastName().trim()));
		auditLogger.log(principal.userId(), context.schoolId(), "LEARNER_CREATED", "learner", learner.id().toString());
		return learner;
	}

	private static LearnerView mapLearner(ResultSet rs) throws SQLException {
		return new LearnerView(
				rs.getObject("id", UUID.class),
				rs.getString("admission_number"),
				rs.getString("first_name"),
				rs.getString("last_name"),
				rs.getString("status"),
				rs.getInt("version"),
				toInstant(rs.getObject("created_at", OffsetDateTime.class)),
				toInstant(rs.getObject("updated_at", OffsetDateTime.class)));
	}

	private static Instant toInstant(OffsetDateTime value) {
		return value == null ? null : value.toInstant();
	}

	public record SchoolMeView(UUID id, String slug, String name, String status, String email, String phone,
			String county, String contactPerson, String brandingColor, String logoUrl, String publicAbout,
			Instant trialEndsAt, String planCode, String subscriptionStatus, Instant currentPeriodEnd) {
	}

	public record DashboardView(UUID schoolId, String schoolName, String schoolSlug, String schoolStatus,
			String roleCode, int activeLearners, int activeTeamMembers) {
	}

	public record LearnerView(UUID id, String admissionNumber, String firstName, String lastName, String status,
			int version, Instant createdAt, Instant updatedAt) {
	}

	public record CreateLearnerRequest(
			@NotBlank(message = "Admission number is required") @Size(max = 40) String admissionNumber,
			@NotBlank(message = "First name is required") @Size(max = 80) String firstName,
			@NotBlank(message = "Last name is required") @Size(max = 80) String lastName) {
	}

}
