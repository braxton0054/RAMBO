package com.example.rambo;

import static org.hamcrest.Matchers.hasItem;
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
class AcademicFlowTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void academicStructureAndGuardianFlow() throws Exception {
		TestPlans.ensure(jdbcTemplate);
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		String adminEmail = "platform-" + suffix + "@example.test";
		String schoolEmail = "school-" + suffix + "@example.test";
		String schoolPassword = "SchoolPass123!";
		createSuperAdmin(adminEmail, "AdminPass123!");

		MvcResult registration = mockMvc.perform(post("/api/public/school-registrations")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "schoolName": "CBC Academy %s",
								  "slug": "cbc-academy-%s",
								  "contactPerson": "Mary Wanjiku",
								  "email": "%s",
								  "phone": "+254711000000",
								  "county": "Kiambu",
								  "password": "%s",
								  "planCode": "STANDARD"
								}
								""".formatted(suffix, suffix, schoolEmail, schoolPassword)))
				.andExpect(status().isOk())
				.andReturn();
		String schoolId = JsonPath.read(registration.getResponse().getContentAsString(), "$.id");
		String adminToken = login(adminEmail, "AdminPass123!");
		mockMvc.perform(post("/api/platform/schools/" + schoolId + "/approve")
						.header("Authorization", "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"planCode\":\"STANDARD\"}"))
				.andExpect(status().isOk());
		String schoolToken = login(schoolEmail, schoolPassword);

		// Academic year and terms
		MvcResult year = mockMvc.perform(post("/api/school/academic-years")
						.header("Authorization", "Bearer " + schoolToken)
						.header("X-School-Id", schoolId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"2026\",\"startsOn\":\"2026-01-05\",\"endsOn\":\"2026-12-04\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("2026"))
				.andExpect(jsonPath("$.terms", hasSize(0)))
				.andReturn();
		String yearId = JsonPath.read(year.getResponse().getContentAsString(), "$.id");

		mockMvc.perform(post("/api/school/academic-years/" + yearId + "/terms")
						.header("Authorization", "Bearer " + schoolToken)
						.header("X-School-Id", schoolId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"Term 1\",\"sequence\":1,\"startsOn\":\"2026-01-05\",\"endsOn\":\"2026-04-10\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sequence").value(1));

		mockMvc.perform(get("/api/school/academic-years")
						.header("Authorization", "Bearer " + schoolToken)
						.header("X-School-Id", schoolId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].terms", hasSize(1)))
				.andExpect(jsonPath("$[0].terms[0].name").value("Term 1"));

		// Class with a stream
		MvcResult schoolClass = mockMvc.perform(post("/api/school/classes")
						.header("Authorization", "Bearer " + schoolToken)
						.header("X-School-Id", schoolId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"Grade 6\",\"level\":\"Grade 6\",\"sortOrder\":6}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Grade 6"))
				.andReturn();
		String classId = JsonPath.read(schoolClass.getResponse().getContentAsString(), "$.id");

		mockMvc.perform(post("/api/school/classes/" + classId + "/streams")
						.header("Authorization", "Bearer " + schoolToken)
						.header("X-School-Id", schoolId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"Blue\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Blue"));

		mockMvc.perform(get("/api/school/classes")
						.header("Authorization", "Bearer " + schoolToken)
						.header("X-School-Id", schoolId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].streams", hasSize(1)))
				.andExpect(jsonPath("$[0].streams[0].name").value("Blue"));

		// Learning areas
		mockMvc.perform(post("/api/school/learning-areas")
						.header("Authorization", "Bearer " + schoolToken)
						.header("X-School-Id", schoolId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"mat\",\"name\":\"Mathematics\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.code").value("MAT"));
		mockMvc.perform(get("/api/school/learning-areas")
						.header("Authorization", "Bearer " + schoolToken)
						.header("X-School-Id", schoolId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[*].name", hasItem("Mathematics")));

		// Learner + guardian link
		MvcResult learner = mockMvc.perform(post("/api/school/learners")
						.header("Authorization", "Bearer " + schoolToken)
						.header("X-School-Id", schoolId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"admissionNumber\":\"ADM-77\",\"firstName\":\"Amani\",\"lastName\":\"Njeri\"}"))
				.andExpect(status().isOk())
				.andReturn();
		String learnerId = JsonPath.read(learner.getResponse().getContentAsString(), "$.id");

		MvcResult guardian = mockMvc.perform(post("/api/school/guardians")
						.header("Authorization", "Bearer " + schoolToken)
						.header("X-School-Id", schoolId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"firstName\":\"Grace\",\"lastName\":\"Njeri\",\"phone\":\"+254722000000\",\"relationship\":\"MOTHER\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.lastName").value("Njeri"))
				.andReturn();
		String guardianId = JsonPath.read(guardian.getResponse().getContentAsString(), "$.id");

		mockMvc.perform(post("/api/school/learners/" + learnerId + "/guardians")
						.header("Authorization", "Bearer " + schoolToken)
						.header("X-School-Id", schoolId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"guardianId\":\"" + guardianId + "\",\"relationship\":\"MOTHER\",\"isPrimary\":true,\"canPickup\":true}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.learnerId").value(learnerId))
				.andExpect(jsonPath("$.isPrimary").value(true));

		mockMvc.perform(get("/api/school/guardians")
						.header("Authorization", "Bearer " + schoolToken)
						.header("X-School-Id", schoolId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].learners", hasSize(1)))
				.andExpect(jsonPath("$[0].learners[0].learnerName").value("Amani Njeri"));

		mockMvc.perform(post("/api/school/learners/" + learnerId + "/guardians")
						.header("Authorization", "Bearer " + schoolToken)
						.header("X-School-Id", schoolId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"guardianId\":\"" + guardianId + "\",\"relationship\":\"MOTHER\",\"isPrimary\":false,\"canPickup\":false}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error").value("ALREADY_LINKED"));
	}

	@Test
	void academicEndpointsEnforceMembershipAndRoles() throws Exception {
		TestPlans.ensure(jdbcTemplate);
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		String schoolEmail = "school-" + suffix + "@example.test";
		String schoolPassword = "SchoolPass123!";
		String schoolId = registerSchool(suffix, schoolEmail, schoolPassword);
		String schoolToken = login(schoolEmail, schoolPassword);

		// Pending school cannot use the workspace.
		mockMvc.perform(get("/api/school/academic-years")
						.header("Authorization", "Bearer " + schoolToken)
						.header("X-School-Id", schoolId))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error").value("SCHOOL_PENDING"));

		// A teacher cannot change academic structure.
		String adminEmail = "platform-" + suffix + "@example.test";
		createSuperAdmin(adminEmail, "AdminPass123!");
		String adminToken = login(adminEmail, "AdminPass123!");
		mockMvc.perform(post("/api/platform/schools/" + schoolId + "/approve")
						.header("Authorization", "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"planCode\":\"STARTER\"}"))
				.andExpect(status().isOk());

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
				schoolId,
				teacherUserId,
				teacherUserId.toString(),
				"teacher-" + suffix + "@example.test");
		String teacherToken = login("teacher-" + suffix + "@example.test", "TeacherPass123!");

		mockMvc.perform(post("/api/school/classes")
						.header("Authorization", "Bearer " + teacherToken)
						.header("X-School-Id", schoolId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"Grade 4\",\"sortOrder\":4}"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error").value("PERMISSION_DENIED"));

		mockMvc.perform(get("/api/school/classes")
						.header("Authorization", "Bearer " + teacherToken)
						.header("X-School-Id", schoolId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(0)));

		// A user from another school cannot use this school's header.
		String otherSuffix = UUID.randomUUID().toString().substring(0, 8);
		String otherEmail = "other-" + otherSuffix + "@example.test";
		registerSchool(otherSuffix, otherEmail, schoolPassword);
		String otherToken = login(otherEmail, schoolPassword);
		mockMvc.perform(get("/api/school/classes")
						.header("Authorization", "Bearer " + otherToken)
						.header("X-School-Id", schoolId))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error").value("SCHOOL_ACCESS_DENIED"));
	}

	private String registerSchool(String suffix, String email, String password) throws Exception {
		MvcResult registration = mockMvc.perform(post("/api/public/school-registrations")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "schoolName": "School %s",
								  "slug": "school-%s",
								  "contactPerson": "Owner %s",
								  "email": "%s",
								  "phone": "+254733000000",
								  "county": "Nairobi",
								  "password": "%s",
								  "planCode": "STARTER"
								}
								""".formatted(suffix, suffix, suffix, email, password)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(notNullValue()))
				.andReturn();
		return JsonPath.read(registration.getResponse().getContentAsString(), "$.id");
	}

	private void createSuperAdmin(String email, String password) {
		jdbcTemplate.update(
				"insert into users (email, password_hash, display_name, platform_role) values (?, ?, 'Platform Admin', 'SUPER_ADMIN')",
				email,
				passwordEncoder.encode(password));
	}

	private String login(String email, String password) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
				.andExpect(status().isOk())
				.andReturn();
		return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
	}

}
