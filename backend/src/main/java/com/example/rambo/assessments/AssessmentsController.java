package com.example.rambo.assessments;

import java.math.BigDecimal;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.rambo.auth.AuthPrincipal;
import com.example.rambo.tenant.SchoolAccessService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/school/assessments")
public class AssessmentsController {

	private static final List<String> TYPES = List.of("FORMATIVE", "SUMMATIVE", "CAT", "EXAM", "PROJECT");

	private final AssessmentsService assessmentsService;
	private final SchoolAccessService schoolAccessService;

	public AssessmentsController(AssessmentsService assessmentsService, SchoolAccessService schoolAccessService) {
		this.assessmentsService = assessmentsService;
		this.schoolAccessService = schoolAccessService;
	}

	@GetMapping
	public List<AssessmentsService.AssessmentView> list(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@RequestParam(required = false) UUID termId,
			@RequestParam(required = false) UUID classId) {
		return assessmentsService.assessments(schoolAccessService.resolve(principal, schoolHeader), termId, classId);
	}

	@GetMapping("/{id}")
	public AssessmentsService.AssessmentDetail detail(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@PathVariable UUID id) {
		return assessmentsService.detail(schoolAccessService.resolve(principal, schoolHeader), id);
	}

	@PostMapping
	public AssessmentsService.AssessmentView create(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@Valid @RequestBody CreateAssessmentRequest request) {
		return assessmentsService.create(
				schoolAccessService.resolve(principal, schoolHeader),
				new AssessmentsService.CreateAssessmentCommand(
						request.termId(),
						request.classId(),
						request.streamId(),
						request.learningAreaId(),
						request.name(),
						request.assessmentType(),
						request.maxScore()));
	}

	@PutMapping("/{id}/results")
	public AssessmentsService.AssessmentDetail recordResults(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@PathVariable UUID id,
			@Valid @RequestBody RecordResultsRequest request) {
		return assessmentsService.recordResults(
				schoolAccessService.resolve(principal, schoolHeader),
				id,
				request.results().stream()
						.map(result -> new AssessmentsService.ResultInput(
								result.learnerId(), result.score(), result.level(), result.comment()))
						.toList());
	}

	@PostMapping("/{id}/submit")
	public AssessmentsService.AssessmentView submit(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@PathVariable UUID id) {
		return assessmentsService.submit(schoolAccessService.resolve(principal, schoolHeader), id);
	}

	@PostMapping("/{id}/approve")
	public AssessmentsService.AssessmentView approve(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@PathVariable UUID id) {
		return assessmentsService.approve(schoolAccessService.resolve(principal, schoolHeader), id);
	}

	@PostMapping("/{id}/publish")
	public AssessmentsService.AssessmentView publish(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@PathVariable UUID id) {
		return assessmentsService.publish(schoolAccessService.resolve(principal, schoolHeader), id);
	}

	public record CreateAssessmentRequest(
			@NotNull(message = "Term is required") UUID termId,
			@NotNull(message = "Class is required") UUID classId,
			UUID streamId,
			@NotNull(message = "Learning area is required") UUID learningAreaId,
			@NotBlank(message = "Assessment name is required") @Size(max = 120) String name,
			@NotBlank(message = "Assessment type is required") String assessmentType,
			@DecimalMin(value = "0.01", message = "Maximum score must be greater than zero") BigDecimal maxScore) {
	}

	public record RecordResultsRequest(
			@NotEmpty(message = "Enter at least one result") @Valid List<ResultRequest> results) {
	}

	public record ResultRequest(
			@NotNull(message = "Learner is required") UUID learnerId,
			@DecimalMin(value = "0", message = "Score cannot be negative") BigDecimal score,
			String level,
			@Size(max = 500) String comment) {
	}

}
