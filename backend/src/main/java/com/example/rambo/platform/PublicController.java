package com.example.rambo.platform;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api")
public class PublicController {

	private final PublicService publicService;

	public PublicController(PublicService publicService) {
		this.publicService = publicService;
	}

	@GetMapping("/public/plans")
	public List<PublicService.PlanView> plans() {
		return publicService.plans();
	}

	@GetMapping("/public/schools/{slug}")
	public PublicService.PublicSchoolView school(@PathVariable String slug) {
		return publicService.publicSchool(slug);
	}

	@GetMapping("/public/releases")
	public List<PublicService.ReleaseView> releases() {
		return publicService.releases();
	}

	@GetMapping("/app/version")
	public PublicService.AppVersionView version() {
		return publicService.versionInfo();
	}

	@PostMapping("/public/school-registrations")
	public PublicService.RegistrationView register(@Valid @RequestBody RegisterSchoolRequest request) {
		return publicService.registerSchool(new PublicService.RegisterSchoolRequest(
				request.schoolName(),
				request.slug(),
				request.contactPerson(),
				request.email(),
				request.phone(),
				request.county(),
				request.registrationNumber(),
				request.password(),
				request.planCode(),
				request.publicAbout()));
	}

	public record RegisterSchoolRequest(
			@NotBlank(message = "School name is required") @Size(max = 120) String schoolName,
			@Size(max = 60, message = "School link must be 60 characters or fewer") String slug,
			@NotBlank(message = "Contact person is required") @Size(max = 160) String contactPerson,
			@NotBlank(message = "Email is required") @Email(message = "Enter a valid email") String email,
			@NotBlank(message = "Phone number is required") @Size(max = 30) String phone,
			@NotBlank(message = "County is required") @Size(max = 80) String county,
			@Size(max = 80) String registrationNumber,
			@NotBlank(message = "Password is required") @Size(min = 8, max = 100, message = "Password must be at least 8 characters") String password,
			@NotBlank(message = "Choose a plan") String planCode,
			@Size(max = 400) String publicAbout) {
	}

}
