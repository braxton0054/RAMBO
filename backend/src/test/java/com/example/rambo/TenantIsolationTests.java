package com.example.rambo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import com.example.rambo.tenant.TenantDatabase;

@SpringBootTest
@Transactional
class TenantIsolationTests {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private TenantDatabase tenantDatabase;

	@Test
	void tenantContextIsolatesLearnerRows() {
		UUID schoolA = createSchool("alpha-" + UUID.randomUUID());
		UUID schoolB = createSchool("beta-" + UUID.randomUUID());

		tenantDatabase.inTenant(schoolA, () -> insertLearner(schoolA, "ADM-001", "Amina", "Achieng"));
		tenantDatabase.inTenant(schoolB, () -> insertLearner(schoolB, "ADM-001", "Brian", "Barasa"));

		Integer countA = tenantDatabase.inTenant(schoolA,
				() -> jdbcTemplate.queryForObject("select count(*) from learners", Integer.class));
		Integer countB = tenantDatabase.inTenant(schoolB,
				() -> jdbcTemplate.queryForObject("select count(*) from learners", Integer.class));

		assertEquals(1, countA);
		assertEquals(1, countB);

		String visibleInA = tenantDatabase.inTenant(schoolA,
				() -> jdbcTemplate.queryForObject("select first_name from learners", String.class));
		String visibleInB = tenantDatabase.inTenant(schoolB,
				() -> jdbcTemplate.queryForObject("select first_name from learners", String.class));

		assertEquals("Amina", visibleInA);
		assertEquals("Brian", visibleInB);
	}

	@Test
	void tenantContextRejectsCrossTenantInsert() {
		UUID schoolA = createSchool("gamma-" + UUID.randomUUID());
		UUID schoolB = createSchool("delta-" + UUID.randomUUID());

		assertThrows(DataAccessException.class, () -> tenantDatabase.inTenant(schoolA,
				() -> insertLearner(schoolB, "ADM-X", "Cross", "Tenant")));
	}

	private UUID createSchool(String slug) {
		return jdbcTemplate.queryForObject(
				"insert into schools (slug, name, status) values (?, ?, 'TRIAL') returning id",
				UUID.class,
				slug,
				"School " + slug);
	}

	private void insertLearner(UUID schoolId, String admissionNumber, String firstName, String lastName) {
		jdbcTemplate.update(
				"insert into learners (school_id, admission_number, first_name, last_name) values (?, ?, ?, ?)",
				schoolId,
				admissionNumber,
				firstName,
				lastName);
	}

}
