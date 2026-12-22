package com.example.rambo.tenant;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Executes database work inside a transaction scoped to one tenant or user.
 * The settings are transaction-local so pooled connections never leak context.
 */
@Component
public class TenantDatabase {

	private final JdbcTemplate jdbcTemplate;
	private final TransactionTemplate transactionTemplate;

	public TenantDatabase(JdbcTemplate jdbcTemplate, PlatformTransactionManager transactionManager) {
		this.jdbcTemplate = jdbcTemplate;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
	}

	public <T> T inTenant(UUID schoolId, Supplier<T> work) {
		Objects.requireNonNull(schoolId, "schoolId is required");
		Objects.requireNonNull(work, "work is required");
		return transactionTemplate.execute(status -> {
			jdbcTemplate.queryForObject(
					"select set_config('app.current_school_id', ?, true)",
					String.class,
					schoolId.toString());
			return work.get();
		});
	}

	public void inTenant(UUID schoolId, Runnable work) {
		Objects.requireNonNull(work, "work is required");
		inTenant(schoolId, () -> {
			work.run();
			return null;
		});
	}

	public <T> T asUser(UUID userId, Supplier<T> work) {
		Objects.requireNonNull(userId, "userId is required");
		Objects.requireNonNull(work, "work is required");
		return transactionTemplate.execute(status -> {
			jdbcTemplate.queryForObject(
					"select set_config('app.current_user_id', ?, true)",
					String.class,
					userId.toString());
			return work.get();
		});
	}

}
