package com.example.rambo.auth;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the first platform account (owner, super admin or support) from
 * environment variables when no matching account exists yet. No credentials
 * are stored in the repository.
 */
@Component
public class BootstrapAdmin implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(BootstrapAdmin.class);
	private static final List<String> ROLES = List.of("OWNER", "SUPER_ADMIN", "PLATFORM_SUPPORT");

	private final JdbcTemplate jdbcTemplate;
	private final PasswordEncoder passwordEncoder;
	private final String email;
	private final String password;
	private final String displayName;
	private final String role;

	public BootstrapAdmin(
			JdbcTemplate jdbcTemplate,
			PasswordEncoder passwordEncoder,
			@Value("${ramobo.bootstrap-admin.email:}") String email,
			@Value("${ramobo.bootstrap-admin.password:}") String password,
			@Value("${ramobo.bootstrap-admin.display-name:Platform Administrator}") String displayName,
			@Value("${ramobo.bootstrap-admin.role:SUPER_ADMIN}") String role) {
		this.jdbcTemplate = jdbcTemplate;
		this.passwordEncoder = passwordEncoder;
		this.email = email == null ? "" : email.trim().toLowerCase();
		this.password = password == null ? "" : password;
		this.displayName = displayName;
		String normalized = role == null ? "" : role.trim().toUpperCase();
		this.role = ROLES.contains(normalized) ? normalized : "SUPER_ADMIN";
	}

	@Override
	public void run(ApplicationArguments args) {
		if (email.isBlank() || password.isBlank()) {
			return;
		}
		List<String> existing = jdbcTemplate.queryForList(
				"select id from users where lower(email) = ?",
				String.class,
				email);
		if (!existing.isEmpty()) {
			return;
		}
		jdbcTemplate.update(
				"insert into users (email, password_hash, display_name, platform_role) values (?, ?, ?, ?)",
				email,
				passwordEncoder.encode(password),
				displayName,
				role);
		log.info("Bootstrapped platform {} account for {}", role, email);
	}

}
