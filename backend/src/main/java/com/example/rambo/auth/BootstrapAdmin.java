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
 * Creates the first platform super admin from environment variables when no
 * matching account exists yet. No credentials are stored in the repository.
 */
@Component
public class BootstrapAdmin implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(BootstrapAdmin.class);

	private final JdbcTemplate jdbcTemplate;
	private final PasswordEncoder passwordEncoder;
	private final String email;
	private final String password;
	private final String displayName;

	public BootstrapAdmin(
			JdbcTemplate jdbcTemplate,
			PasswordEncoder passwordEncoder,
			@Value("${ramobo.bootstrap-admin.email:}") String email,
			@Value("${ramobo.bootstrap-admin.password:}") String password,
			@Value("${ramobo.bootstrap-admin.display-name:Platform Administrator}") String displayName) {
		this.jdbcTemplate = jdbcTemplate;
		this.passwordEncoder = passwordEncoder;
		this.email = email == null ? "" : email.trim().toLowerCase();
		this.password = password == null ? "" : password;
		this.displayName = displayName;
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
				"insert into users (email, password_hash, display_name, platform_role) values (?, ?, ?, 'SUPER_ADMIN')",
				email,
				passwordEncoder.encode(password),
				displayName);
		log.info("Bootstrapped platform super admin account for {}", email);
	}

}
