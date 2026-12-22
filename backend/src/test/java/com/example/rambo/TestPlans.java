package com.example.rambo;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Plans are real configuration, not seeded demo data, so tests create the
 * plans they need inside their own transaction.
 */
final class TestPlans {

	private TestPlans() {
	}

	static void ensure(JdbcTemplate jdbcTemplate) {
		for (String code : new String[] { "STARTER", "STANDARD", "PREMIUM" }) {
			jdbcTemplate.update(
					"""
					insert into plans (code, name, description, monthly_price_kes, quarterly_price_kes, annual_price_kes)
					values (?, ?, 'Test plan', 1000, 2800, 10000)
					on conflict (code) do nothing
					""",
					code,
					code.substring(0, 1) + code.substring(1).toLowerCase());
		}
	}

}
