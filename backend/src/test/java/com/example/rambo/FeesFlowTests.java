package com.example.rambo;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FeesFlowTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void chargesPaymentsAllocationsAndReceipts() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		Setup setup = setupSchool(suffix);

		String learnerId = postJson(setup, "/api/school/learners",
				"{\"admissionNumber\":\"ADM-500\",\"firstName\":\"Neema\",\"lastName\":\"Wanjiru\"}", "$.id");
		String itemId = postJson(setup, "/api/school/fee-items",
				"{\"name\":\"Tuition\",\"amount\":20000}", "$.id");

		String firstCharge = postJson(setup, "/api/school/fee-charges",
				"{\"learnerId\":\"" + learnerId + "\",\"feeItemId\":\"" + itemId
						+ "\",\"description\":\"Tuition Term 1\",\"amount\":20000}",
				"$.id");
		postJson(setup, "/api/school/fee-charges",
				"{\"learnerId\":\"" + learnerId + "\",\"description\":\"Transport\",\"amount\":5000}", "$.id");

		// Partial payment allocates against the oldest charge first.
		mockMvc.perform(post("/api/school/payments")
						.header("Authorization", "Bearer " + setup.token())
						.header("X-School-Id", setup.schoolId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"learnerId\":\"" + learnerId
								+ "\",\"amount\":15000,\"method\":\"MPESA\",\"reference\":\"QK12345\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.receiptNumber").value("RCPT-000001"))
				.andExpect(jsonPath("$.allocated").value(15000))
				.andExpect(jsonPath("$.unallocated").value(0))
				.andExpect(jsonPath("$.allocations", hasSize(1)))
				.andExpect(jsonPath("$.allocations[0].chargeId").value(firstCharge));

		// Duplicate reference is rejected.
		mockMvc.perform(post("/api/school/payments")
						.header("Authorization", "Bearer " + setup.token())
						.header("X-School-Id", setup.schoolId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"learnerId\":\"" + learnerId
								+ "\",\"amount\":1000,\"method\":\"MPESA\",\"reference\":\"QK12345\"}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error").value("DUPLICATE_PAYMENT"));

		// Overpayment is kept as an unallocated credit and gets the next receipt number.
		mockMvc.perform(post("/api/school/payments")
						.header("Authorization", "Bearer " + setup.token())
						.header("X-School-Id", setup.schoolId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"learnerId\":\"" + learnerId
								+ "\",\"amount\":15000,\"method\":\"CASH\",\"reference\":\"CASH-1\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.receiptNumber").value("RCPT-000002"))
				.andExpect(jsonPath("$.allocated").value(10000))
				.andExpect(jsonPath("$.unallocated").value(5000));

		mockMvc.perform(get("/api/school/learners/" + learnerId + "/statement")
						.header("Authorization", "Bearer " + setup.token())
						.header("X-School-Id", setup.schoolId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalCharged").value(25000))
				.andExpect(jsonPath("$.totalPaid").value(30000))
				.andExpect(jsonPath("$.balance").value(-5000))
				.andExpect(jsonPath("$.charges", hasSize(2)))
				.andExpect(jsonPath("$.payments", hasSize(2)))
				.andExpect(jsonPath("$.payments[0].receiptNumber").value("RCPT-000001"));

		mockMvc.perform(get("/api/school/payments")
						.header("Authorization", "Bearer " + setup.token())
						.header("X-School-Id", setup.schoolId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)));
	}

	@Test
	void feesRequireFinanceRoleAndTenantMembership() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		Setup setup = setupSchool(suffix);

		UUID teacherUserId = jdbcTemplate.queryForObject(
				"insert into users (email, password_hash, display_name) values (?, ?, 'Teacher') returning id",
				UUID.class,
				"teacher-" + suffix + "@example.test",
				passwordEncoder.encode("TeacherPass123!"));
		jdbcTemplate.update(
				"""
				insert into school_memberships (school_id, user_id, subject, email, display_name, role_code, status)
				values (?::uuid, ?, ?, ?, 'Teacher', 'TEACHER', 'ACTIVE')
				""",
				setup.schoolId(),
				teacherUserId,
				teacherUserId.toString(),
				"teacher-" + suffix + "@example.test");
		String teacherToken = login("teacher-" + suffix + "@example.test", "TeacherPass123!");

		mockMvc.perform(post("/api/school/fee-items")
						.header("Authorization", "Bearer " + teacherToken)
						.header("X-School-Id", setup.schoolId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"Tuition\",\"amount\":1000}"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error").value("PERMISSION_DENIED"));

		String otherSuffix = UUID.randomUUID().toString().substring(0, 8);
		Setup other = setupSchool(otherSuffix);
		mockMvc.perform(get("/api/school/fee-items")
						.header("Authorization", "Bearer " + other.token())
						.header("X-School-Id", setup.schoolId()))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error").value("SCHOOL_ACCESS_DENIED"));
	}

	private Setup setupSchool(String suffix) throws Exception {
		TestPlans.ensure(jdbcTemplate);
		String adminEmail = "platform-" + suffix + "@example.test";
		jdbcTemplate.update(
				"insert into users (email, password_hash, display_name, platform_role) values (?, ?, 'Platform Admin', 'SUPER_ADMIN')",
				adminEmail,
				passwordEncoder.encode("AdminPass123!"));
		String schoolEmail = "school-" + suffix + "@example.test";
		String schoolPassword = "SchoolPass123!";
		MvcResult registration = mockMvc.perform(post("/api/public/school-registrations")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "schoolName": "Fees School %s",
								  "slug": "fees-%s",
								  "contactPerson": "Owner %s",
								  "email": "%s",
								  "phone": "+254766000000",
								  "county": "Nairobi",
								  "password": "%s",
								  "planCode": "STANDARD"
								}
								""".formatted(suffix, suffix, suffix, schoolEmail, schoolPassword)))
				.andExpect(status().isOk())
				.andReturn();
		String schoolId = JsonPath.read(registration.getResponse().getContentAsString(), "$.id");
		String adminToken = login(adminEmail, "AdminPass123!");
		mockMvc.perform(post("/api/platform/schools/" + schoolId + "/approve")
						.header("Authorization", "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"planCode\":\"STANDARD\"}"))
				.andExpect(status().isOk());
		return new Setup(schoolId, login(schoolEmail, schoolPassword));
	}

	private String postJson(Setup setup, String path, String body, String jsonPath) throws Exception {
		MvcResult result = mockMvc.perform(post(path)
						.header("Authorization", "Bearer " + setup.token())
						.header("X-School-Id", setup.schoolId())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk())
				.andExpect(jsonPath(jsonPath).value(notNullValue()))
				.andReturn();
		return JsonPath.read(result.getResponse().getContentAsString(), jsonPath);
	}

	private String login(String email, String password) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
				.andExpect(status().isOk())
				.andReturn();
		return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
	}

	private record Setup(String schoolId, String token) {
	}

}
