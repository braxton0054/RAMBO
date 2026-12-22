package com.example.rambo.academics;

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
import com.example.rambo.tenant.SchoolAccessService.SchoolContext;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/school")
public class AcademicsController {

	private final AcademicsService academicsService;
	private final SchoolAccessService schoolAccessService;

	public AcademicsController(AcademicsService academicsService, SchoolAccessService schoolAccessService) {
		this.academicsService = academicsService;
		this.schoolAccessService = schoolAccessService;
	}

	@GetMapping("/academic-years")
	public List<AcademicsService.AcademicYearView> academicYears(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader) {
		return academicsService.academicYears(schoolAccessService.resolve(principal, schoolHeader));
	}

	@PostMapping("/academic-years")
	public AcademicsService.AcademicYearView createAcademicYear(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@Valid @RequestBody CreateYearRequest request) {
		SchoolContext context = schoolAccessService.resolve(principal, schoolHeader);
		return academicsService.createAcademicYear(context,
				new AcademicsService.CreateYearCommand(request.name(), request.startsOn(), request.endsOn()));
	}

	@PostMapping("/academic-years/{yearId}/terms")
	public AcademicsService.TermView createTerm(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@PathVariable UUID yearId,
			@Valid @RequestBody CreateTermRequest request) {
		SchoolContext context = schoolAccessService.resolve(principal, schoolHeader);
		return academicsService.createTerm(context, yearId,
				new AcademicsService.CreateTermCommand(request.name(), request.sequence(), request.startsOn(),
						request.endsOn()));
	}

	@GetMapping("/classes")
	public List<AcademicsService.ClassView> classes(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader) {
		return academicsService.classes(schoolAccessService.resolve(principal, schoolHeader));
	}

	@PostMapping("/classes")
	public AcademicsService.ClassView createClass(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@Valid @RequestBody CreateClassRequest request) {
		SchoolContext context = schoolAccessService.resolve(principal, schoolHeader);
		return academicsService.createClass(context,
				new AcademicsService.CreateClassCommand(request.name(), request.level(), request.sortOrder()));
	}

	@PostMapping("/classes/{classId}/streams")
	public AcademicsService.StreamView createStream(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@PathVariable UUID classId,
			@Valid @RequestBody CreateStreamRequest request) {
		SchoolContext context = schoolAccessService.resolve(principal, schoolHeader);
		return academicsService.createStream(context, classId,
				new AcademicsService.CreateStreamCommand(request.name(), request.classTeacherMembershipId()));
	}

	@GetMapping("/learning-areas")
	public List<AcademicsService.LearningAreaView> learningAreas(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader) {
		return academicsService.learningAreas(schoolAccessService.resolve(principal, schoolHeader));
	}

	@PostMapping("/learning-areas")
	public AcademicsService.LearningAreaView createLearningArea(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@Valid @RequestBody CreateLearningAreaRequest request) {
		SchoolContext context = schoolAccessService.resolve(principal, schoolHeader);
		return academicsService.createLearningArea(context,
				new AcademicsService.CreateLearningAreaCommand(request.code(), request.name()));
	}

	public record CreateYearRequest(
			@NotBlank(message = "Year name is required") @Size(max = 40) String name,
			@NotNull(message = "Start date is required") java.time.LocalDate startsOn,
			@NotNull(message = "End date is required") java.time.LocalDate endsOn) {
	}

	public record CreateTermRequest(
			@NotBlank(message = "Term name is required") @Size(max = 40) String name,
			@Min(value = 1, message = "Term sequence must be between 1 and 6")
			@Max(value = 6, message = "Term sequence must be between 1 and 6") int sequence,
			@NotNull(message = "Start date is required") java.time.LocalDate startsOn,
			@NotNull(message = "End date is required") java.time.LocalDate endsOn) {
	}

	public record CreateClassRequest(
			@NotBlank(message = "Class name is required") @Size(max = 60) String name,
			@Size(max = 40) String level,
			@Min(value = 0, message = "Sort order cannot be negative") int sortOrder) {
	}

	public record CreateStreamRequest(
			@NotBlank(message = "Stream name is required") @Size(max = 60) String name,
			UUID classTeacherMembershipId) {
	}

	public record CreateLearningAreaRequest(
			@NotBlank(message = "Learning area code is required") @Size(max = 20) String code,
			@NotBlank(message = "Learning area name is required") @Size(max = 120) String name) {
	}

}
