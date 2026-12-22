package com.example.rambo.staff;

import java.util.List;
import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.rambo.auth.AuthPrincipal;
import com.example.rambo.tenant.SchoolAccessService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/school/staff")
public class StaffController {

	private final StaffService staffService;
	private final SchoolAccessService schoolAccessService;

	public StaffController(StaffService staffService, SchoolAccessService schoolAccessService) {
		this.staffService = staffService;
		this.schoolAccessService = schoolAccessService;
	}

	@GetMapping
	public List<StaffService.StaffView> staff(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader) {
		return staffService.staff(schoolAccessService.resolve(principal, schoolHeader));
	}

	@PostMapping
	public StaffService.InviteResult invite(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@Valid @RequestBody InviteStaffRequest request) {
		return staffService.invite(
				schoolAccessService.resolve(principal, schoolHeader),
				new StaffService.InviteStaffCommand(
						request.email(),
						request.displayName(),
						request.roleCode()));
	}

	@PutMapping("/{membershipId}/role")
	public StaffService.StaffView changeRole(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@PathVariable UUID membershipId,
			@Valid @RequestBody ChangeRoleRequest request) {
		return staffService.changeRole(
				schoolAccessService.resolve(principal, schoolHeader),
				membershipId,
				request.roleCode());
	}

	@PutMapping("/{membershipId}/status")
	public StaffService.StaffView changeStatus(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@PathVariable UUID membershipId,
			@Valid @RequestBody ChangeStatusRequest request) {
		return staffService.setStatus(
				schoolAccessService.resolve(principal, schoolHeader),
				membershipId,
				request.status());
	}

	public record InviteStaffRequest(
			@NotBlank(message = "Email is required") @Email(message = "Enter a valid email") @Size(max = 160) String email,
			@NotBlank(message = "Full name is required") @Size(max = 160) String displayName,
			@NotBlank(message = "Role is required") String roleCode) {
	}

	public record ChangeRoleRequest(@NotBlank(message = "Role is required") String roleCode) {
	}

	public record ChangeStatusRequest(@NotBlank(message = "Status is required") String status) {
	}

}
