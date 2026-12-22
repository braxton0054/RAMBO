package com.example.rambo;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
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
class AttendanceFlowTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void recordsAndUpdatesDailyAttendance() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		Setup setup = setupSchool(suffix);
		String learnerId = postJson(setup, "/api/school/learners",
				"{\"admissionNumber\":\"ADM-800\",\"firstName\":\"Taji\",\"lastName\":\"Mwangi\"}", "$.id");
		String date = LocalDate.now().toString();

		mockMvc.perform(post("/api/school/attendance")
						.header("Authorization", "Bearer " + setup.token())
						.header("X-School-Id", setup.schoolId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"date":"%s","entries":[{"learnerId":"%s","status":"PRESENT","note":"On time"}]}
								""".formatted(date, learnerId)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.recorded").value(1))
				.andExpect(jsonPath("$.present").value(1))
				.andExpect(jsonPath("$.entries", hasSize(1)))
				.andExpect(jsonPath("$.entries[0].status").value("PRESENT"));

		// Same learner and date updates the existing record instead of duplicating it.
		mockMvc.perform(post("/api/school/attendance")
						.header("Authorization", "Bearer " + setup.token())
						.header("X-School-Id", setup.schoolId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"date":"%s","entries":[{"learnerId":"%s","status":"ABSENT","note":"Sick"}]}
								""".formatted(date, learnerId)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.recorded").value(1))
				.andExpect(jsonPath("$.absent").value(1))
				.andExpect(jsonPath("$.entries[0].status").value("ABSENT"));

		mockMvc.perform(get("/api/school/attendance?date=" + date)
						.header("Authorization", "Bearer " + setup.token())
						.header("X-School-Id", setup.schoolId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.absent").value(1))
				.andExpect(jsonPath("$.entries[0].note").value("Sick"));

		mockMvc.perform(post("/api/school/attendance")
						.header("Authorization", "Bearer " + setup.token())
						.header("X-School-Id", setup.schoolId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"date":"%s","entries":[{"learnerId":"%s","status":"HOLIDAY"}]}
								""".formatted(date, learnerId)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID_STATUS"));

		mockMvc.perform(post("/api/school/attendance")
						.header("Authorization", "Bearer " + setup.token())
						.header("X-School-Id", setup.schoolId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"date":"2099-01-01","entries":[{"learnerId":"%s","status":"PRESENT"}]}
								""".formatted(learnerId)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID_DATE"));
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
								  "schoolName": "Attendance School %s",
								  "slug": "attendance-%s",
								  "contactPerson": "Owner %s",
								  "email": "%s",
								  "phone": "+254777000000",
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
