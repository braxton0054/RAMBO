package com.example.rambo.platform;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.Normalizer;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.rambo.shared.ApiException;
import com.example.rambo.shared.AuditLogger;
import com.example.rambo.tenant.TenantDatabase;

@Service
public class PublicService {

	private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");

	private final JdbcTemplate jdbcTemplate;
	private final TenantDatabase tenantDatabase;
	private final PasswordEncoder passwordEncoder;
	private final AuditLogger auditLogger;
	private final String appVersion;

	public PublicService(
			JdbcTemplate jdbcTemplate,
			TenantDatabase tenantDatabase,
			PasswordEncoder passwordEncoder,
			AuditLogger auditLogger,
			@Value("${ramobo.app.version:0.1.0}") String appVersion) {
		this.jdbcTemplate = jdbcTemplate;
		this.tenantDatabase = tenantDatabase;
		this.passwordEncoder = passwordEncoder;
		this.auditLogger = auditLogger;
		this.appVersion = appVersion;
	}

	public List<PlanView> plans() {
		return jdbcTemplate.query(
				"""
				select code, name, description, monthly_price_kes, quarterly_price_kes, annual_price_kes
				from plans where active = true order by sort_order, code
				""",
				(rs, rowNum) -> new PlanView(
						rs.getString("code"),
						rs.getString("name"),
						rs.getString("description"),
						rs.getBigDecimal("monthly_price_kes"),
						rs.getBigDecimal("quarterly_price_kes"),
						rs.getBigDecimal("annual_price_kes")));
	}

	@Transactional
	public RegistrationView registerSchool(RegisterSchoolRequest request) {
		String schoolName = request.schoolName().trim();
		String email = request.email().trim().toLowerCase(Locale.ROOT);
		String slug = normalizeSlug(request.slug(), schoolName);

		Integer duplicateSchools = jdbcTemplate.queryForObject(
				"""
				select count(*) from schools
				where status <> 'REJECTED'
				  and (lower(trim(name)) = lower(trim(?)) or lower(coalesce(email, '')) = ?)
				""",
				Integer.class,
				schoolName,
				email);
		if (duplicateSchools != null && duplicateSchools > 0) {
			throw ApiException.conflict("DUPLICATE_SCHOOL", "A school with that name or email already exists.");
		}
		Integer existingUsers = jdbcTemplate.queryForObject(
				"select count(*) from users where lower(email) = ?",
				Integer.class,
				email);
		if (existingUsers != null && existingUsers > 0) {
			throw ApiException.conflict("EMAIL_IN_USE", "An account with that email already exists. Please sign in instead.");
		}
		Integer duplicateSlug = jdbcTemplate.queryForObject(
				"select count(*) from schools where slug = ?",
				Integer.class,
				slug);
		if (duplicateSlug != null && duplicateSlug > 0) {
			throw ApiException.conflict("SLUG_IN_USE", "That school link is already taken. Choose another.");
		}
		Integer activePlan = jdbcTemplate.queryForObject(
				"select count(*) from plans where code = ? and active = true",
				Integer.class,
				request.planCode());
		if (activePlan == null || activePlan == 0) {
			throw ApiException.badRequest("INVALID_PLAN", "Select a valid subscription plan.");
		}

		UUID schoolId;
		try {
			schoolId = jdbcTemplate.queryForObject(
					"""
					insert into schools (slug, name, status, email, phone, county, contact_person,
						registration_number, public_about)
					values (?, ?, 'PENDING', ?, ?, ?, ?, ?, ?)
					returning id
					""",
					UUID.class,
					slug,
					schoolName,
					email,
					request.phone().trim(),
					request.county().trim(),
					request.contactPerson().trim(),
					blankToNull(request.registrationNumber()),
					blankToNull(request.publicAbout()));
		}
		catch (DuplicateKeyException ex) {
			throw ApiException.conflict("SLUG_IN_USE", "That school link is already taken. Choose another.");
		}

		UUID userId = jdbcTemplate.queryForObject(
				"insert into users (email, password_hash, display_name) values (?, ?, ?) returning id",
				UUID.class,
				email,
				passwordEncoder.encode(request.password()),
				request.contactPerson().trim());

		UUID finalSchoolId = schoolId;
		UUID finalUserId = userId;
		tenantDatabase.inTenant(finalSchoolId, () -> jdbcTemplate.update(
				"""
				insert into school_memberships (school_id, user_id, subject, email, display_name, role_code, status)
				values (?, ?, ?, ?, ?, 'SCHOOL_ADMIN', 'INVITED')
				""",
				finalSchoolId,
				finalUserId,
				finalUserId.toString(),
				email,
				request.contactPerson().trim()));

		auditLogger.log(userId, schoolId, "SCHOOL_REGISTRATION_SUBMITTED", "school", schoolId.toString());

		return new RegistrationView(
				schoolId,
				slug,
				schoolName,
				"PENDING",
				"School registration received. A platform administrator will review it before your three-month trial starts.");
	}

	public PublicSchoolView publicSchool(String slug) {
		List<PublicSchoolView> schools = jdbcTemplate.query(
				"""
				select slug, name, status, county, branding_color, logo_url, public_about, created_at
				from schools
				where slug = ? and status in ('TRIAL', 'ACTIVE', 'RESTRICTED', 'SUSPENDED')
				""",
				(rs, rowNum) -> new PublicSchoolView(
						rs.getString("slug"),
						rs.getString("name"),
						rs.getString("status"),
						rs.getString("county"),
						rs.getString("branding_color"),
						rs.getString("logo_url"),
						rs.getString("public_about"),
						rs.getObject("created_at", java.time.OffsetDateTime.class).toInstant()),
				slug);
		return schools.stream().findFirst()
				.orElseThrow(() -> ApiException.notFound("SCHOOL_NOT_FOUND", "School page not found."));
	}

	public AppVersionView versionInfo() {
		List<ReleaseView> releases = releases();
		String latestVersion = jdbcTemplate.query(
				"select version from app_releases order by published_at desc limit 1",
				(rs, rowNum) -> rs.getString("version")).stream().findFirst().orElse(appVersion);
		return new AppVersionView(latestVersion, appVersion, "STABLE", releases);
	}

	public List<ReleaseView> releases() {
		return jdbcTemplate.query(
				"""
				select platform, channel, version, file_name, url, sha256, size_bytes,
				       release_notes, available, published_at
				from app_releases
				where channel = 'STABLE'
				order by platform
				""",
				(rs, rowNum) -> mapRelease(rs));
	}

	public static ReleaseView mapRelease(ResultSet rs) throws SQLException {
		return new ReleaseView(
				rs.getString("platform"),
				rs.getString("channel"),
				rs.getString("version"),
				rs.getString("file_name"),
				rs.getString("url"),
				rs.getString("sha256"),
				rs.getObject("size_bytes", Long.class),
				rs.getString("release_notes"),
				rs.getBoolean("available"),
				rs.getObject("published_at", java.time.OffsetDateTime.class).toInstant());
	}

	static String normalizeSlug(String requestedSlug, String schoolName) {
		String base = requestedSlug == null || requestedSlug.isBlank() ? schoolName : requestedSlug;
		String normalized = Normalizer.normalize(base, Normalizer.Form.NFD)
				.replaceAll("\\p{M}", "")
				.toLowerCase(Locale.ROOT)
				.replaceAll("[^a-z0-9]+", "-")
				.replaceAll("(^-+|-+$)", "");
		if (normalized.isBlank()) {
			throw ApiException.badRequest("INVALID_SLUG", "Enter a valid school link using letters, numbers and dashes.");
		}
		if (normalized.length() > 60) {
			normalized = normalized.substring(0, 60).replaceAll("-+$", "");
		}
		if (!SLUG_PATTERN.matcher(normalized).matches()) {
			throw ApiException.badRequest("INVALID_SLUG", "School link may only use lowercase letters, numbers and dashes.");
		}
		return normalized;
	}

	private static String blankToNull(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		return value.trim();
	}

	public record PlanView(String code, String name, String description, BigDecimal monthlyPriceKes,
			BigDecimal quarterlyPriceKes, BigDecimal annualPriceKes) {
	}

	public record RegisterSchoolRequest(
			String schoolName,
			String slug,
			String contactPerson,
			String email,
			String phone,
			String county,
			String registrationNumber,
			String password,
			String planCode,
			String publicAbout) {
	}

	public record RegistrationView(UUID id, String slug, String name, String status, String message) {
	}

	public record PublicSchoolView(String slug, String name, String status, String county, String brandingColor,
			String logoUrl, String publicAbout, Instant createdAt) {
	}

	public record ReleaseView(String platform, String channel, String version, String fileName, String url,
			String sha256, Long sizeBytes, String releaseNotes, boolean available, Instant publishedAt) {
	}

	public record AppVersionView(String version, String minimumSupported, String channel,
			List<ReleaseView> downloads) {
	}

}
