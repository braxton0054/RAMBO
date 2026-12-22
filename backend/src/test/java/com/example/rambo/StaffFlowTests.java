package com.example.rambo;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
class StaffFlowTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void adminInvitesAndManagesStaff() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		Setup setup = setupSchool(suffix);

		MvcResult invite = mockMvc.perform(post("/api/school/staff")
						.header("Authorization", "Bearer " + setup.schoolToken())
						.header("X-School-Id", setup.schoolId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"teacher-%s@example.test","displayName":"Mary Teacher","roleCode":"TEACHER"}
								""".formatted(suffix)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.staff.roleCode").value("TEACHER"))
				.andExpect(jsonPath("$.staff.status").value("ACTIVE"))
				.andExpect(jsonPath("$.temporaryPassword").value(notNullValue()))
				.andReturn();
		String membershipId = JsonPath.read(invite.getResponse().getContentAsString(), "$.staff.membershipId");
		String tempPassword = JsonPath.read(invite.getResponse().getContentAsString(), "$.temporaryPassword");

		// The invited teacher can sign in with the temporary password.
		mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"teacher-%s@example.test\",\"password\":\"%s\"}"
								.formatted(suffix, tempPassword)))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/school/staff")
						.header("Authorization", "Bearer " + setup.schoolToken())
						.header("X-School-Id", setup.schoolId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)));

		mockMvc.perform(put("/api/school/staff/" + membershipId + "/role")
						.header("Authorization", "Bearer " + setup.schoolToken())
						.header("X-School-Id", setup.schoolId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"roleCode\":\"BURSAR\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.roleCode").value("BURSAR"));

		mockMvc.perform(put("/api/school/staff/" + membershipId + "/status")
						.header("Authorization", "Bearer " + setup.schoolToken())
						.header("X-School-Id", setup.schoolId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"SUSPENDED\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("SUSPENDED"));

		// Duplicate invite is rejected.
		mockMvc.perform(post("/api/school/staff")
						.header("Authorization", "Bearer " + setup.schoolToken())
						.header("X-School-Id", setup.schoolId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"teacher-%s@example.test","displayName":"Mary Teacher","roleCode":"TEACHER"}
								""".formatted(suffix)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error").value("STAFF_EXISTS"));
	}

	@Test
	void staffManagementIsAdminOnlyAndTenantScoped() throws Exception {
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

		mockMvc.perform(post("/api/school/staff")
						.header("Authorization", "Bearer " + teacherToken)
						.header("X-School-Id", setup.schoolId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"another-%s@example.test","displayName":"Another","roleCode":"TEACHER"}
								""".formatted(suffix)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error").value("PERMISSION_DENIED"));

		// Staff from another school cannot see this school's staff.
		String otherSuffix = UUID.randomUUID().toString().substring(0, 8);
		Setup other = setupSchool(otherSuffix);
		mockMvc.perform(get("/api/school/staff")
						.header("Authorization", "Bearer " + other.schoolToken())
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
								  "schoolName": "Staff School %s",
								  "slug": "staff-%s",
								  "contactPerson": "Owner %s",
								  "email": "%s",
								  "phone": "+254755000000",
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

	private String login(String email, String password) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
				.andExpect(status().isOk())
				.andReturn();
		return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
	}

	private record Setup(String schoolId, String schoolToken) {
	}

}
