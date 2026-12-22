package com.example.rambo;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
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
class PlatformFlowTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void registrationApprovalAndTenantLearnerFlow() throws Exception {
		TestPlans.ensure(jdbcTemplate);
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		String adminEmail = "admin-" + suffix + "@example.test";
		String schoolAdminEmail = "owner-" + suffix + "@example.test";
		String schoolPassword = "SchoolPass123!";
		String slug = "academy-" + suffix;
		createSuperAdmin(adminEmail, "AdminPass123!");

		String registrationBody = """
				{
				  "schoolName": "Academy %s",
				  "slug": "%s",
				  "contactPerson": "Jane Doe",
				  "email": "%s",
				  "phone": "+254700000001",
				  "county": "Nairobi",
				  "registrationNumber": "REG-%s",
				  "password": "%s",
				  "planCode": "STANDARD",
				  "publicAbout": "A private CBC school."
				}
				""".formatted(suffix, slug, schoolAdminEmail, suffix, schoolPassword);

		MvcResult registration = mockMvc.perform(post("/api/public/school-registrations")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registrationBody))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PENDING"))
				.andExpect(jsonPath("$.slug").value(slug))
				.andExpect(jsonPath("$.id").value(notNullValue()))
				.andReturn();
		String schoolId = JsonPath.read(registration.getResponse().getContentAsString(), "$.id");

		String schoolToken = login(schoolAdminEmail, schoolPassword);

		mockMvc.perform(get("/api/school").header("Authorization", "Bearer " + schoolToken))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error").value("SCHOOL_PENDING"));

		String adminToken = login(adminEmail, "AdminPass123!");

		mockMvc.perform(get("/api/platform/schools/" + schoolId).header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PENDING"));

		mockMvc.perform(post("/api/platform/schools/" + schoolId + "/approve")
						.header("Authorization", "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"planCode\":\"STANDARD\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("TRIAL"))
				.andExpect(jsonPath("$.planCode").value("STANDARD"))
				.andExpect(jsonPath("$.subscriptionStatus").value("TRIAL"))
				.andExpect(jsonPath("$.trialEndsAt").value(notNullValue()));

		mockMvc.perform(get("/api/public/schools/" + slug))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Academy " + suffix))
				.andExpect(jsonPath("$.status").value("TRIAL"));

		mockMvc.perform(get("/api/school").header("Authorization", "Bearer " + schoolToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("TRIAL"))
				.andExpect(jsonPath("$.planCode").value("STANDARD"));

		mockMvc.perform(post("/api/school/learners")
						.header("Authorization", "Bearer " + schoolToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"admissionNumber\":\"ADM-001\",\"firstName\":\"Amina\",\"lastName\":\"Achieng\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.admissionNumber").value("ADM-001"))
				.andExpect(jsonPath("$.firstName").value("Amina"));

		mockMvc.perform(get("/api/school/learners").header("Authorization", "Bearer " + schoolToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].admissionNumber").value("ADM-001"));

		mockMvc.perform(get("/api/school/dashboard").header("Authorization", "Bearer " + schoolToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.activeLearners").value(1))
				.andExpect(jsonPath("$.activeTeamMembers").value(1));

		String otherSuffix = UUID.randomUUID().toString().substring(0, 8);
		String otherSlug = "other-" + otherSuffix;
		String otherBody = """
				{
				  "schoolName": "Other Academy %s",
				  "slug": "%s",
				  "contactPerson": "John Otieno",
				  "email": "other-%s@example.test",
				  "phone": "+254700000002",
				  "county": "Kisumu",
				  "password": "SchoolPass123!",
				  "planCode": "STARTER"
				}
				""".formatted(otherSuffix, otherSlug, otherSuffix);
		MvcResult otherRegistration = mockMvc.perform(post("/api/public/school-registrations")
						.contentType(MediaType.APPLICATION_JSON)
						.content(otherBody))
				.andExpect(status().isOk())
				.andReturn();
		String otherSchoolId = JsonPath.read(otherRegistration.getResponse().getContentAsString(), "$.id");

		mockMvc.perform(get("/api/school")
						.header("Authorization", "Bearer " + schoolToken)
						.header("X-School-Id", otherSchoolId))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error").value("SCHOOL_ACCESS_DENIED"));
	}

	@Test
	void publicRegistrationValidationRejectsBadInput() throws Exception {
		mockMvc.perform(post("/api/public/school-registrations")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"schoolName\":\"\",\"email\":\"not-an-email\",\"password\":\"short\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fields.schoolName").value("School name is required"));
	}

	@Test
	void protectedEndpointsRequireAuthentication() throws Exception {
		mockMvc.perform(get("/api/school"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error").value("UNAUTHENTICATED"));
		mockMvc.perform(get("/api/platform/summary"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void publicPlansAndVersionMetadataAreAvailable() throws Exception {
		TestPlans.ensure(jdbcTemplate);
		mockMvc.perform(get("/api/public/plans"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[*].code", hasItem("STARTER")));
		mockMvc.perform(get("/api/app/version"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.version").value("0.1.0"))
				.andExpect(jsonPath("$.downloads", hasSize(3)))
				.andExpect(jsonPath("$.downloads[*].platform", hasItem("WINDOWS")))
				.andExpect(jsonPath("$.downloads[*].platform", hasItem("ANDROID")));
	}

	@Test
	void platformSupportCannotApproveSchools() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		String email = "support-" + suffix + "@example.test";
		jdbcTemplate.update(
				"insert into users (email, password_hash, display_name, platform_role) values (?, ?, ?, 'PLATFORM_SUPPORT')",
				email,
				passwordEncoder.encode("SupportPass123!"),
				"Support User");
		String token = login(email, "SupportPass123!");
		mockMvc.perform(get("/api/platform/summary").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/platform/schools/" + UUID.randomUUID() + "/approve")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"planCode\":\"STARTER\"}"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error").value("SUPER_ADMIN_REQUIRED"));
	}

	@Test
	void superAdminManagesSubscriptionPlans() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		String adminEmail = "plans-" + suffix + "@example.test";
		createSuperAdmin(adminEmail, "AdminPass123!");
		String adminToken = login(adminEmail, "AdminPass123!");
		String code = "TERMLY_" + suffix.toUpperCase();

		mockMvc.perform(post("/api/platform/plans")
						.header("Authorization", "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"code":"%s","name":"Termly","description":"A real configured plan",
								 "monthlyPriceKes":4500,"quarterlyPriceKes":12500,"annualPriceKes":44000,
								 "active":true,"sortOrder":9}
								""".formatted(code)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.code").value(code))
				.andExpect(jsonPath("$.active").value(true));

		mockMvc.perform(get("/api/public/plans"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[*].code", hasItem(code)));

		mockMvc.perform(post("/api/platform/plans")
						.header("Authorization", "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"code":"%s","name":"Termly duplicate","description":"duplicate",
								 "monthlyPriceKes":1,"quarterlyPriceKes":1,"annualPriceKes":1,
								 "active":true,"sortOrder":9}
								""".formatted(code)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error").value("PLAN_EXISTS"));

		mockMvc.perform(put("/api/platform/plans/" + code)
						.header("Authorization", "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"name":"Termly (retired)","description":"No longer offered",
								 "monthlyPriceKes":4500,"quarterlyPriceKes":12500,"annualPriceKes":44000,
								 "active":false,"sortOrder":9}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.active").value(false));

		mockMvc.perform(get("/api/public/plans"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[*].code", not(hasItem(code))));
	}

	private void createSuperAdmin(String email, String password) {
		jdbcTemplate.update(
				"insert into users (email, password_hash, display_name, platform_role) values (?, ?, ?, 'SUPER_ADMIN')",
				email,
				passwordEncoder.encode(password),
				"Platform Admin");
	}

	private String login(String email, String password) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.token").value(notNullValue()))
				.andReturn();
		return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
	}

}
