package com.example.rambo.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.rambo.shared.ApiException;
import com.example.rambo.tenant.TenantDatabase;

@Service
public class AuthService {

	private static final int TOKEN_BYTES = 32;
	private static final long SESSION_DAYS = 7;

	private final JdbcTemplate jdbcTemplate;
	private final TenantDatabase tenantDatabase;
	private final PasswordEncoder passwordEncoder;
	private final SecureRandom secureRandom = new SecureRandom();

	public AuthService(JdbcTemplate jdbcTemplate, TenantDatabase tenantDatabase, PasswordEncoder passwordEncoder) {
		this.jdbcTemplate = jdbcTemplate;
		this.tenantDatabase = tenantDatabase;
		this.passwordEncoder = passwordEncoder;
	}

	@Transactional
	public LoginResponse login(String rawEmail, String password, String userAgent) {
		String email = rawEmail == null ? "" : rawEmail.trim().toLowerCase();
		List<UserRow> users = jdbcTemplate.query(
				"select id, email, password_hash, display_name, platform_role, status from users where lower(email) = ?",
				(rs, rowNum) -> new UserRow(
						rs.getObject("id", UUID.class),
						rs.getString("email"),
						rs.getString("password_hash"),
						rs.getString("display_name"),
						rs.getString("platform_role"),
						rs.getString("status")),
				email);

		UserRow user = users.stream().findFirst().orElse(null);
		if (user == null || !"ACTIVE".equals(user.status())
				|| !passwordEncoder.matches(password == null ? "" : password, user.passwordHash())) {
			throw ApiException.unauthorized("Invalid email or password.");
		}

		String token = generateToken();
		Instant expiresAt = Instant.now().plus(SESSION_DAYS, ChronoUnit.DAYS);
		jdbcTemplate.update(
				"insert into auth_sessions (user_id, token_hash, user_agent, expires_at) values (?, ?, ?, ?)",
				user.id(),
				hashToken(token),
				truncate(userAgent, 500),
				java.sql.Timestamp.from(expiresAt));

		return new LoginResponse(token, expiresAt, toView(loadPrincipal(user.id()).orElseThrow()));
	}

	public Optional<AuthPrincipal> authenticateToken(String token) {
		if (token == null || token.isBlank()) {
			return Optional.empty();
		}
		List<UUID> userIds = jdbcTemplate.query(
				"""
				select s.user_id
				from auth_sessions s
				join users u on u.id = s.user_id
				where s.token_hash = ?
				  and s.revoked_at is null
				  and s.expires_at > now()
				  and u.status = 'ACTIVE'
				""",
				(rs, rowNum) -> rs.getObject("user_id", UUID.class),
				hashToken(token));
		return userIds.stream().findFirst().flatMap(this::loadPrincipal);
	}

	public Optional<AuthPrincipal> loadPrincipal(UUID userId) {
		List<AuthPrincipal> users = jdbcTemplate.query(
				"select id, email, display_name, platform_role from users where id = ? and status = 'ACTIVE'",
				(rs, rowNum) -> new AuthPrincipal(
						rs.getObject("id", UUID.class),
						rs.getString("email"),
						rs.getString("display_name"),
						rs.getString("platform_role"),
						List.of()),
				userId);
		AuthPrincipal base = users.stream().findFirst().orElse(null);
		if (base == null) {
			return Optional.empty();
		}
		List<AuthPrincipal.Membership> memberships = tenantDatabase.asUser(userId,
				() -> jdbcTemplate.query(
						"""
						select m.school_id, s.name, s.slug, s.status, m.role_code
						from school_memberships m
						join schools s on s.id = m.school_id
						where m.user_id = ? and m.status in ('ACTIVE', 'INVITED')
						order by s.name
						""",
						(rs, rowNum) -> new AuthPrincipal.Membership(
								rs.getObject("school_id", UUID.class),
								rs.getString("name"),
								rs.getString("slug"),
								rs.getString("status"),
								rs.getString("role_code")),
						userId));
		return Optional.of(new AuthPrincipal(
				base.userId(),
				base.email(),
				base.displayName(),
				base.platformRole(),
				memberships));
	}

	public void logout(String token) {
		if (token != null && !token.isBlank()) {
			jdbcTemplate.update(
					"update auth_sessions set revoked_at = now() where token_hash = ? and revoked_at is null",
					hashToken(token));
		}
	}

	public static UserView toView(AuthPrincipal principal) {
		List<MembershipView> memberships = principal.memberships().stream()
				.map(m -> new MembershipView(
						m.schoolId(),
						m.schoolName(),
						m.schoolSlug(),
						m.schoolStatus(),
						m.roleCode()))
				.toList();
		return new UserView(
				principal.userId(),
				principal.email(),
				principal.displayName(),
				principal.platformRole(),
				memberships);
	}

	public static String hashToken(String token) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 is not available", ex);
		}
	}

	private String generateToken() {
		byte[] bytes = new byte[TOKEN_BYTES];
		secureRandom.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	private static String truncate(String value, int maxLength) {
		if (value == null || value.length() <= maxLength) {
			return value;
		}
		return value.substring(0, maxLength);
	}

	private record UserRow(UUID id, String email, String passwordHash, String displayName, String platformRole,
			String status) {
	}

	public record LoginResponse(String token, Instant expiresAt, UserView user) {
	}

	public record UserView(UUID userId, String email, String displayName, String platformRole,
			List<MembershipView> memberships) {
	}

	public record MembershipView(UUID schoolId, String schoolName, String schoolSlug, String schoolStatus,
			String roleCode) {
	}

}
