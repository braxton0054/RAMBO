package com.example.rambo.attendance;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.rambo.auth.AuthPrincipal;
import com.example.rambo.tenant.SchoolAccessService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/school/attendance")
public class AttendanceController {

	private final AttendanceService attendanceService;
	private final SchoolAccessService schoolAccessService;

	public AttendanceController(AttendanceService attendanceService, SchoolAccessService schoolAccessService) {
		this.attendanceService = attendanceService;
		this.schoolAccessService = schoolAccessService;
	}

	@GetMapping
	public AttendanceService.AttendanceDay day(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
		LocalDate target = date == null ? LocalDate.now() : date;
		return attendanceService.day(schoolAccessService.resolve(principal, schoolHeader), target);
	}

	@PostMapping
	public AttendanceService.AttendanceDay record(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@Valid @RequestBody RecordAttendanceRequest request) {
		return attendanceService.record(
				schoolAccessService.resolve(principal, schoolHeader),
				request.date(),
				request.entries().stream()
						.map(entry -> new AttendanceService.EntryInput(entry.learnerId(), entry.status(), entry.note()))
						.toList());
	}

	public record RecordAttendanceRequest(
			@NotNull(message = "Attendance date is required") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
			@NotEmpty(message = "Enter at least one learner") @Valid List<EntryRequest> entries) {
	}

	public record EntryRequest(
			@NotNull(message = "Learner is required") UUID learnerId,
			@NotBlank(message = "Status is required") String status,
			@Size(max = 200) String note) {
	}

}
