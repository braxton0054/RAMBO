package com.example.rambo.reports;

import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.rambo.auth.AuthPrincipal;
import com.example.rambo.tenant.SchoolAccessService;

@RestController
@RequestMapping("/api/school")
public class ReportsController {

	private final ReportsService reportsService;
	private final SchoolAccessService schoolAccessService;

	public ReportsController(ReportsService reportsService, SchoolAccessService schoolAccessService) {
		this.reportsService = reportsService;
		this.schoolAccessService = schoolAccessService;
	}

	@GetMapping("/learners/{learnerId}/report-card")
	public ReportsService.ReportCardView reportCard(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@PathVariable UUID learnerId,
			@RequestParam UUID termId) {
		return reportsService.reportCard(schoolAccessService.resolve(principal, schoolHeader), learnerId, termId);
	}

}
