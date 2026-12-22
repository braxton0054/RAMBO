package com.example.rambo.platform;

import java.util.List;
import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.rambo.auth.AuthPrincipal;
import com.example.rambo.shared.ApiException;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/platform")
public class PlatformController {

	private final PlatformService platformService;

	public PlatformController(PlatformService platformService) {
		this.platformService = platformService;
	}

	@GetMapping("/summary")
	public PlatformService.PlatformSummaryView summary(@AuthenticationPrincipal AuthPrincipal principal) {
		requirePlatform(principal);
		return platformService.summary();
	}

	@GetMapping("/schools")
	public List<PlatformService.SchoolAdminView> schools(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestParam(required = false) String status) {
		requirePlatform(principal);
		return platformService.schools(status);
	}

	@GetMapping("/schools/{id}")
	public PlatformService.SchoolAdminView school(@AuthenticationPrincipal AuthPrincipal principal,
			@PathVariable UUID id) {
		requirePlatform(principal);
		return platformService.school(id);
	}

	@PostMapping("/schools/{id}/approve")
	public PlatformService.SchoolAdminView approve(@AuthenticationPrincipal AuthPrincipal principal,
			@PathVariable UUID id, @Valid @RequestBody ApproveRequest request) {
		requireSuperAdmin(principal);
		return platformService.approve(id, request.planCode().trim().toUpperCase(), principal.userId());
	}

	@PostMapping("/schools/{id}/reject")
	public PlatformService.SchoolAdminView reject(@AuthenticationPrincipal AuthPrincipal principal,
			@PathVariable UUID id) {
		requireSuperAdmin(principal);
		return platformService.reject(id, principal.userId());
	}

	@PostMapping("/schools/{id}/suspend")
	public PlatformService.SchoolAdminView suspend(@AuthenticationPrincipal AuthPrincipal principal,
			@PathVariable UUID id) {
		requireSuperAdmin(principal);
		return platformService.suspend(id, principal.userId());
	}

	@PostMapping("/schools/{id}/reactivate")
	public PlatformService.SchoolAdminView reactivate(@AuthenticationPrincipal AuthPrincipal principal,
			@PathVariable UUID id) {
		requireSuperAdmin(principal);
		return platformService.reactivate(id, principal.userId());
	}

	@GetMapping("/plans")
	public List<PlatformService.PlanAdminView> plans(@AuthenticationPrincipal AuthPrincipal principal) {
		requirePlatform(principal);
		return platformService.plans();
	}

	@PostMapping("/plans")
	public PlatformService.PlanAdminView createPlan(@AuthenticationPrincipal AuthPrincipal principal,
			@Valid @RequestBody CreatePlanRequest request) {
		requireSuperAdmin(principal);
		return platformService.createPlan(
				new PlatformService.CreatePlanCommand(
						request.code(),
						request.name(),
						request.description(),
						request.monthlyPriceKes(),
						request.quarterlyPriceKes(),
						request.annualPriceKes(),
						request.active(),
						request.sortOrder()),
				principal.userId());
	}

	@PutMapping("/plans/{code}")
	public PlatformService.PlanAdminView updatePlan(@AuthenticationPrincipal AuthPrincipal principal,
			@PathVariable String code,
			@Valid @RequestBody UpdatePlanRequest request) {
		requireSuperAdmin(principal);
		return platformService.updatePlan(
				code,
				new PlatformService.UpdatePlanCommand(
						request.name(),
						request.description(),
						request.monthlyPriceKes(),
						request.quarterlyPriceKes(),
						request.annualPriceKes(),
						request.active(),
						request.sortOrder()),
				principal.userId());
	}

	private static void requirePlatform(AuthPrincipal principal) {
		if (principal == null || !principal.isPlatformUser()) {
			throw ApiException.forbidden("PLATFORM_ACCESS_REQUIRED", "Platform staff access is required.");
		}
	}

	private static void requireSuperAdmin(AuthPrincipal principal) {
		if (principal == null || !principal.isSuperAdmin()) {
			throw ApiException.forbidden("SUPER_ADMIN_REQUIRED", "Super Admin access is required.");
		}
	}

	public record ApproveRequest(@NotBlank(message = "Choose a plan") String planCode) {
	}

	public record CreatePlanRequest(
			@NotBlank(message = "Plan code is required") @Size(max = 30) String code,
			@NotBlank(message = "Plan name is required") @Size(max = 80) String name,
			@NotBlank(message = "Plan description is required") @Size(max = 500) String description,
			@NotNull(message = "Monthly price is required") @DecimalMin(value = "0", message = "Price cannot be negative") java.math.BigDecimal monthlyPriceKes,
			@NotNull(message = "Quarterly price is required") @DecimalMin(value = "0", message = "Price cannot be negative") java.math.BigDecimal quarterlyPriceKes,
			@NotNull(message = "Annual price is required") @DecimalMin(value = "0", message = "Price cannot be negative") java.math.BigDecimal annualPriceKes,
			boolean active,
			@Min(value = 0, message = "Sort order cannot be negative") int sortOrder) {
	}

	public record UpdatePlanRequest(
			@NotBlank(message = "Plan name is required") @Size(max = 80) String name,
			@NotBlank(message = "Plan description is required") @Size(max = 500) String description,
			@NotNull(message = "Monthly price is required") @DecimalMin(value = "0", message = "Price cannot be negative") java.math.BigDecimal monthlyPriceKes,
			@NotNull(message = "Quarterly price is required") @DecimalMin(value = "0", message = "Price cannot be negative") java.math.BigDecimal quarterlyPriceKes,
			@NotNull(message = "Annual price is required") @DecimalMin(value = "0", message = "Price cannot be negative") java.math.BigDecimal annualPriceKes,
			boolean active,
			@Min(value = 0, message = "Sort order cannot be negative") int sortOrder) {
	}

}
