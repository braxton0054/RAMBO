package com.example.rambo.platform;

import java.util.List;
import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.rambo.auth.AuthPrincipal;
import com.example.rambo.shared.ApiException;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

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

}
