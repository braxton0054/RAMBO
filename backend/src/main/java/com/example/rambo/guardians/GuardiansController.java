package com.example.rambo.guardians;

import java.util.List;
import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.rambo.auth.AuthPrincipal;
import com.example.rambo.tenant.SchoolAccessService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/school")
public class GuardiansController {

	private final GuardiansService guardiansService;
	private final SchoolAccessService schoolAccessService;

	public GuardiansController(GuardiansService guardiansService, SchoolAccessService schoolAccessService) {
		this.guardiansService = guardiansService;
		this.schoolAccessService = schoolAccessService;
	}

	@GetMapping("/guardians")
	public List<GuardiansService.GuardianView> guardians(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader) {
		return guardiansService.guardians(schoolAccessService.resolve(principal, schoolHeader));
	}

	@PostMapping("/guardians")
	public GuardiansService.GuardianView createGuardian(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@Valid @RequestBody CreateGuardianRequest request) {
		return guardiansService.createGuardian(
				schoolAccessService.resolve(principal, schoolHeader),
				new GuardiansService.CreateGuardianCommand(
						request.firstName(),
						request.lastName(),
						request.phone(),
						request.email(),
						request.relationship()));
	}

	@PostMapping("/learners/{learnerId}/guardians")
	public GuardiansService.LinkedLearner linkGuardian(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@PathVariable UUID learnerId,
			@Valid @RequestBody LinkGuardianRequest request) {
		return guardiansService.linkLearner(
				schoolAccessService.resolve(principal, schoolHeader),
				learnerId,
				new GuardiansService.LinkGuardianCommand(
						request.guardianId(),
						request.relationship(),
						request.isPrimary(),
						request.canPickup()));
	}

	public record CreateGuardianRequest(
			@NotBlank(message = "First name is required") @Size(max = 80) String firstName,
			@NotBlank(message = "Last name is required") @Size(max = 80) String lastName,
			@Size(max = 30) String phone,
			@Email(message = "Enter a valid email") @Size(max = 160) String email,
			@NotBlank(message = "Relationship is required") String relationship) {
	}

	public record LinkGuardianRequest(
			@NotNull(message = "Choose a guardian") UUID guardianId,
			@NotBlank(message = "Relationship is required") String relationship,
			boolean isPrimary,
			boolean canPickup) {
	}

}
