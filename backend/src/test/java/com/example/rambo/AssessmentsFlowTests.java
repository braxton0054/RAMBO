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
class AssessmentsFlowTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void assessmentWorkflowLocksResultsAfterApproval() throws Exception {
		TestPlans.ensure(jdbcTemplate);
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		Setup setup = setupSchool(suffix);

		String yearId = postJson(setup.schoolToken(), setup.schoolId(), "/api/school/academic-years",
				"{\"name\":\"2026\",\"startsOn\":\"2026-01-05\",\"endsOn\":\"2026-12-04\"}", "$.id");
		String termId = postJson(setup.schoolToken(), setup.schoolId(),
				"/api/school/academic-years/" + yearId + "/terms",
				"{\"name\":\"Term 1\",\"sequence\":1,\"startsOn\":\"2026-01-05\",\"endsOn\":\"2026-04-10\"}", "$.id");
		String classId = postJson(setup.schoolToken(), setup.schoolId(), "/api/school/classes",
				"{\"name\":\"Grade 5\",\"sortOrder\":5}", "$.id");
		String areaId = postJson(setup.schoolToken(), setup.schoolId(), "/api/school/learning-areas",
				"{\"code\":\"eng\",\"name\":\"English\"}", "$.id");
		String learnerId = postJson(setup.schoolToken(), setup.schoolId(), "/api/school/learners",
				"{\"admissionNumber\":\"ADM-90\",\"firstName\":\"Zawadi\",\"lastName\":\"Otieno\"}", "$.id");

		String assessmentId = postJson(setup.schoolToken(), setup.schoolId(), "/api/school/assessments",
				"""
				{"termId":"%s","classId":"%s","learningAreaId":"%s","name":"English CAT 1",
				 "assessmentType":"CAT","maxScore":50}
				""".formatted(termId, classId, areaId), "$.id");

		mockMvc.perform(put("/api/school/assessments/" + assessmentId + "/results")
						.header("Authorization", "Bearer " + setup.schoolToken())
						.header("X-School-Id", setup.schoolId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"results\":[{\"learnerId\":\"" + learnerId
								+ "\",\"score\":42,\"level\":\"ME\",\"comment\":\"Good progress\"}]}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.results", hasSize(1)))
				.andExpect(jsonPath("$.results[0].level").value("ME"));

		// Score above the maximum is rejected.
		mockMvc.perform(put("/api/school/assessments/" + assessmentId + "/results")
						.header("Authorization", "Bearer " + setup.schoolToken())
						.header("X-School-Id", setup.schoolId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"results\":[{\"learnerId\":\"" + learnerId + "\",\"score\":99}]}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID_SCORE"));

		mockMvc.perform(post("/api/school/assessments/" + assessmentId + "/submit")
						.header("Authorization", "Bearer " + setup.schoolToken())
						.header("X-School-Id", setup.schoolId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("SUBMITTED"));

		// Results are locked after submission.
		mockMvc.perform(put("/api/school/assessments/" + assessmentId + "/results")
						.header("Authorization", "Bearer " + setup.schoolToken())
						.header("X-School-Id", setup.schoolId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"results\":[{\"learnerId\":\"" + learnerId + "\",\"score\":45}]}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error").value("ASSESSMENT_LOCKED"));

		// Publishing before approval is rejected.
		mockMvc.perform(post("/api/school/assessments/" + assessmentId + "/publish")
						.header("Authorization", "Bearer " + setup.schoolToken())
						.header("X-School-Id", setup.schoolId()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error").value("INVALID_STATE"));

		mockMvc.perform(post("/api/school/assessments/" + assessmentId + "/approve")
						.header("Authorization", "Bearer " + setup.schoolToken())
						.header("X-School-Id", setup.schoolId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("APPROVED"));

		mockMvc.perform(post("/api/school/assessments/" + assessmentId + "/publish")
						.header("Authorization", "Bearer " + setup.schoolToken())
						.header("X-School-Id", setup.schoolId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PUBLISHED"));

		mockMvc.perform(get("/api/school/assessments/" + assessmentId)
						.header("Authorization", "Bearer " + setup.schoolToken())
						.header("X-School-Id", setup.schoolId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assessment.status").value("PUBLISHED"))
				.andExpect(jsonPath("$.results", hasSize(1)));

		// The published result feeds the term report card.
		mockMvc.perform(get("/api/school/learners/" + learnerId + "/report-card?termId=" + termId)
						.header("Authorization", "Bearer " + setup.schoolToken())
						.header("X-School-Id", setup.schoolId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.learnerName").value("Zawadi Otieno"))
				.andExpect(jsonPath("$.learningAreaCount").value(1))
				.andExpect(jsonPath("$.areas[0].learningAreaName").value("English"))
				.andExpect(jsonPath("$.areas[0].averagePercent").value(84.0))
				.andExpect(jsonPath("$.areas[0].level").value("EE"))
				.andExpect(jsonPath("$.overallPercent").value(84.0))
				.andExpect(jsonPath("$.overallLevel").value("EE"))
				.andExpect(jsonPath("$.attendance.daysRecorded").value(0))
				.andExpect(jsonPath("$.feesBalance").value(0));
	}

	@Test
	void teacherCanRecordButNotApprove() throws Exception {
		TestPlans.ensure(jdbcTemplate);
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		Setup setup = setupSchool(suffix);
		String termId = postJson(setup.schoolToken(), setup.schoolId(), "/api/school/academic-years",
				"{\"name\":\"2026\",\"startsOn\":\"2026-01-05\",\"endsOn\":\"2026-12-04\"}", "$.id");
		termId = postJson(setup.schoolToken(), setup.schoolId(),
				"/api/school/academic-years/" + termId + "/terms",
				"{\"name\":\"Term 1\",\"sequence\":1,\"startsOn\":\"2026-01-05\",\"endsOn\":\"2026-04-10\"}", "$.id");
		String classId = postJson(setup.schoolToken(), setup.schoolId(), "/api/school/classes",
				"{\"name\":\"Grade 5\",\"sortOrder\":5}", "$.id");
		String areaId = postJson(setup.schoolToken(), setup.schoolId(), "/api/school/learning-areas",
				"{\"code\":\"kis\",\"name\":\"Kiswahili\"}", "$.id");
		String assessmentId = postJson(setup.schoolToken(), setup.schoolId(), "/api/school/assessments",
				"""
				{"termId":"%s","classId":"%s","learningAreaId":"%s","name":"Kiswahili Quiz",
				 "assessmentType":"FORMATIVE","maxScore":20}
				""".formatted(termId, classId, areaId), "$.id");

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

		mockMvc.perform(post("/api/school/assessments/" + assessmentId + "/submit")
						.header("Authorization", "Bearer " + teacherToken)
						.header("X-School-Id", setup.schoolId()))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/school/assessments/" + assessmentId + "/approve")
						.header("Authorization", "Bearer " + teacherToken)
						.header("X-School-Id", setup.schoolId()))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error").value("PERMISSION_DENIED"));
	}

	private Setup setupSchool(String suffix) throws Exception {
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
								  "schoolName": "Assessment School %s",
								  "slug": "assessment-%s",
								  "contactPerson": "Owner %s",
								  "email": "%s",
								  "phone": "+254744000000",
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

	private String postJson(String token, String schoolId, String path, String body, String jsonPath)
			throws Exception {
		MvcResult result = mockMvc.perform(post(path)
						.header("Authorization", "Bearer " + token)
						.header("X-School-Id", schoolId)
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

	private record Setup(String schoolId, String schoolToken) {
	}

}
