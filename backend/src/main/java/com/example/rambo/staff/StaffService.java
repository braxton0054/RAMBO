package com.example.rambo.staff;

import java.security.SecureRandom;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.rambo.shared.ApiException;
import com.example.rambo.shared.AuditLogger;
import com.example.rambo.tenant.SchoolAccessService.SchoolContext;
import com.example.rambo.tenant.TenantDatabase;

@Service
public class StaffService {

	public static final List<String> ROLES = List.of("SCHOOL_ADMIN", "HEADTEACHER", "TEACHER", "BURSAR");

	private static final String PASSWORD_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
	private static final SecureRandom RANDOM = new SecureRandom();

	private final JdbcTemplate jdbcTemplate;
	private final TenantDatabase tenantDatabase;
	private final PasswordEncoder passwordEncoder;
	private final AuditLogger auditLogger;

	public StaffService(JdbcTemplate jdbcTemplate, TenantDatabase tenantDatabase, PasswordEncoder passwordEncoder,
			AuditLogger auditLogger) {
		this.jdbcTemplate = jdbcTemplate;
		this.tenantDatabase = tenantDatabase;
		this.passwordEncoder = passwordEncoder;
		this.auditLogger = auditLogger;
	}

	public List<StaffView> staff(SchoolContext context) {
		return tenantDatabase.inTenant(context.schoolId(), () -> jdbcTemplate.query(
				"""
				select m.id as membership_id, m.user_id, u.email, u.display_name, m.role_code, m.status, m.created_at
				from school_memberships m
				join users u on u.id = m.user_id
				order by u.display_name
				""",
				(rs, rowNum) -> mapStaff(rs)));
	}

	@Transactional
	public InviteResult invite(SchoolContext context, InviteStaffCommand command) {
		requireAdmin(context);
		String role = normalizeRole(command.roleCode());
		String email = command.email().trim().toLowerCase(Locale.ROOT);
		String displayName = command.displayName().trim();

		InviteResult result = tenantDatabase.inTenant(context.schoolId(), () -> {
			List<UserRow> existingUsers = jdbcTemplate.query(
					"select id, status from users where lower(email) = ?",
					(rs, rowNum) -> new UserRow(rs.getObject("id", UUID.class), rs.getString("status")),
					email);
			UUID userId;
			String temporaryPassword = null;
			if (existingUsers.isEmpty()) {
				temporaryPassword = generateTemporaryPassword();
				userId = jdbcTemplate.queryForObject(
						"insert into users (email, password_hash, display_name) values (?, ?, ?) returning id",
						UUID.class,
						email,
						passwordEncoder.encode(temporaryPassword),
						displayName);
			}
			else {
				UserRow user = existingUsers.getFirst();
				if (!"ACTIVE".equals(user.status())) {
					throw ApiException.conflict("ACCOUNT_INACTIVE", "That email belongs to an inactive account.");
				}
				userId = user.id();
			}

			Integer duplicate = jdbcTemplate.queryForObject(
					"select count(*) from school_memberships where school_id = ? and user_id = ?",
					Integer.class,
					context.schoolId(),
					userId);
			if (duplicate != null && duplicate > 0) {
				throw ApiException.conflict("STAFF_EXISTS", "That person is already a member of this school.");
			}

			StaffView staff = jdbcTemplate.queryForObject(
					"""
					insert into school_memberships (school_id, user_id, subject, email, display_name, role_code, status)
					values (?, ?, ?, ?, ?, ?, 'ACTIVE')
					returning id as membership_id, user_id, email, display_name, role_code, status, created_at
					""",
					(rs, rowNum) -> mapStaff(rs),
					context.schoolId(),
					userId,
					userId.toString(),
					email,
					displayName,
					role);
			return new InviteResult(staff, temporaryPassword);
		});

		auditLogger.log(context.principal().userId(), context.schoolId(), "STAFF_ADDED", "membership",
				result.staff().membershipId().toString());
		return result;
	}

	@Transactional
	public StaffView changeRole(SchoolContext context, UUID membershipId, String roleCode) {
		requireAdmin(context);
		String role = normalizeRole(roleCode);
		StaffView staff = tenantDatabase.inTenant(context.schoolId(), () -> {
			MembershipRow membership = requireMembership(membershipId);
			if (membership.userId().equals(context.principal().userId())) {
				throw ApiException.badRequest("CANNOT_CHANGE_OWN_ROLE", "You cannot change your own role.");
			}
			jdbcTemplate.update(
					"update school_memberships set role_code = ?, updated_at = now() where id = ?",
					role,
					membershipId);
			return staffById(membershipId);
		});
		auditLogger.log(context.principal().userId(), context.schoolId(), "STAFF_ROLE_CHANGED", "membership",
				membershipId.toString());
		return staff;
	}

	@Transactional
	public StaffView setStatus(SchoolContext context, UUID membershipId, String status) {
		requireAdmin(context);
		String normalized = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
		if (!List.of("ACTIVE", "SUSPENDED").contains(normalized)) {
			throw ApiException.badRequest("INVALID_STATUS", "Status must be ACTIVE or SUSPENDED.");
		}
		StaffView staff = tenantDatabase.inTenant(context.schoolId(), () -> {
			MembershipRow membership = requireMembership(membershipId);
			if (membership.userId().equals(context.principal().userId())) {
				throw ApiException.badRequest("CANNOT_CHANGE_OWN_STATUS", "You cannot change your own access.");
			}
			if ("SCHOOL_ADMIN".equals(membership.roleCode()) && "SUSPENDED".equals(normalized)) {
				Integer otherAdmins = jdbcTemplate.queryForObject(
						"select count(*) from school_memberships where role_code = 'SCHOOL_ADMIN' and status = 'ACTIVE' and id <> ?",
						Integer.class,
						membershipId);
				if (otherAdmins == null || otherAdmins == 0) {
					throw ApiException.conflict("LAST_ADMIN", "A school must keep at least one active administrator.");
				}
			}
			jdbcTemplate.update(
					"update school_memberships set status = ?, updated_at = now() where id = ?",
					normalized,
					membershipId);
			return staffById(membershipId);
		});
		auditLogger.log(context.principal().userId(), context.schoolId(), "STAFF_STATUS_CHANGED", "membership",
				membershipId.toString());
		return staff;
	}

	private MembershipRow requireMembership(UUID membershipId) {
		return jdbcTemplate.query(
				"select id, user_id, role_code from school_memberships where id = ?",
				(rs, rowNum) -> new MembershipRow(
						rs.getObject("id", UUID.class),
						rs.getObject("user_id", UUID.class),
						rs.getString("role_code")),
				membershipId).stream().findFirst()
				.orElseThrow(() -> ApiException.notFound("STAFF_NOT_FOUND", "Staff member not found."));
	}

	private StaffView staffById(UUID membershipId) {
		return jdbcTemplate.query(
				"""
				select m.id as membership_id, m.user_id, u.email, u.display_name, m.role_code, m.status, m.created_at
				from school_memberships m
				join users u on u.id = m.user_id
				where m.id = ?
				""",
				(rs, rowNum) -> mapStaff(rs),
				membershipId).stream().findFirst()
				.orElseThrow(() -> ApiException.notFound("STAFF_NOT_FOUND", "Staff member not found."));
	}

	private static void requireAdmin(SchoolContext context) {
		if (!context.hasAnyRole("SCHOOL_ADMIN")) {
			throw ApiException.forbidden("PERMISSION_DENIED", "Only school administrators can manage staff.");
		}
	}

	private static String normalizeRole(String roleCode) {
		String role = roleCode == null ? "" : roleCode.trim().toUpperCase(Locale.ROOT);
		if (!ROLES.contains(role)) {
			throw ApiException.badRequest("INVALID_ROLE", "Role must be one of " + String.join(", ", ROLES) + ".");
		}
		return role;
	}

	private static String generateTemporaryPassword() {
		StringBuilder builder = new StringBuilder(14);
		for (int i = 0; i < 14; i++) {
			builder.append(PASSWORD_ALPHABET.charAt(RANDOM.nextInt(PASSWORD_ALPHABET.length())));
		}
		return builder.toString();
	}

	private static StaffView mapStaff(ResultSet rs) throws SQLException {
		OffsetDateTime createdAt = rs.getObject("created_at", OffsetDateTime.class);
		return new StaffView(
				rs.getObject("membership_id", UUID.class),
				rs.getObject("user_id", UUID.class),
				rs.getString("email"),
				rs.getString("display_name"),
				rs.getString("role_code"),
				rs.getString("status"),
				createdAt == null ? null : createdAt.toInstant());
	}

	private record UserRow(UUID id, String status) {
	}

	private record MembershipRow(UUID id, UUID userId, String roleCode) {
	}

	public record InviteStaffCommand(String email, String displayName, String roleCode) {
	}

	public record StaffView(UUID membershipId, UUID userId, String email, String displayName, String roleCode,
			String status, Instant createdAt) {
	}

	public record InviteResult(StaffView staff, String temporaryPassword) {
	}

}
