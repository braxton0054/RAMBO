package com.example.rambo.reports;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.example.rambo.shared.ApiException;
import com.example.rambo.tenant.SchoolAccessService.SchoolContext;
import com.example.rambo.tenant.TenantDatabase;

@Service
public class ReportsService {

	private final JdbcTemplate jdbcTemplate;
	private final TenantDatabase tenantDatabase;

	public ReportsService(JdbcTemplate jdbcTemplate, TenantDatabase tenantDatabase) {
		this.jdbcTemplate = jdbcTemplate;
		this.tenantDatabase = tenantDatabase;
	}

	public ReportCardView reportCard(SchoolContext context, UUID learnerId, UUID termId) {
		return tenantDatabase.inTenant(context.schoolId(), () -> {
			LearnerRow learner = jdbcTemplate.query(
					"select id, admission_number, first_name, last_name from learners where id = ?",
					(rs, rowNum) -> new LearnerRow(
							rs.getObject("id", UUID.class),
							rs.getString("admission_number"),
							rs.getString("first_name") + " " + rs.getString("last_name")),
					learnerId).stream().findFirst()
					.orElseThrow(() -> ApiException.notFound("LEARNER_NOT_FOUND", "Learner not found."));

			TermRow term = jdbcTemplate.query(
					"""
					select t.id, t.name, t.starts_on, t.ends_on, y.name as year_name
					from terms t
					join academic_years y on y.id = t.academic_year_id
					where t.id = ?
					""",
					(rs, rowNum) -> new TermRow(
							rs.getObject("id", UUID.class),
							rs.getString("name"),
							rs.getString("year_name"),
							rs.getObject("starts_on", LocalDate.class),
							rs.getObject("ends_on", LocalDate.class)),
					termId).stream().findFirst()
					.orElseThrow(() -> ApiException.notFound("TERM_NOT_FOUND", "Academic term not found."));

			SchoolRow school = jdbcTemplate.query(
					"select name, logo_url, branding_color from schools where id = ?",
					(rs, rowNum) -> new SchoolRow(
							rs.getString("name"),
							rs.getString("logo_url"),
							rs.getString("branding_color")),
					context.schoolId()).stream().findFirst()
					.orElseThrow(() -> ApiException.notFound("SCHOOL_NOT_FOUND", "School not found."));

			List<AssessmentLine> lines = jdbcTemplate.query(
					"""
					select la.id as learning_area_id, la.name as learning_area_name,
					       a.name as assessment_name, a.max_score, r.score, r.level
					from assessment_results r
					join assessments a on a.id = r.assessment_id
					join learning_areas la on la.id = a.learning_area_id
					where r.learner_id = ? and a.term_id = ? and a.status = 'PUBLISHED'
					order by la.name, a.created_at
					""",
					(rs, rowNum) -> new AssessmentLine(
							rs.getObject("learning_area_id", UUID.class),
							rs.getString("learning_area_name"),
							rs.getString("assessment_name"),
							rs.getBigDecimal("score"),
							rs.getBigDecimal("max_score"),
							rs.getString("level")),
					learnerId,
					termId);

			Map<UUID, List<AssessmentLine>> byArea = new LinkedHashMap<>();
			Map<UUID, String> areaNames = new LinkedHashMap<>();
			for (AssessmentLine line : lines) {
				byArea.computeIfAbsent(line.learningAreaId(), key -> new ArrayList<>()).add(line);
				areaNames.put(line.learningAreaId(), line.learningAreaName());
			}

			List<AreaReport> areas = new ArrayList<>();
			BigDecimal totalScore = BigDecimal.ZERO;
			BigDecimal totalMax = BigDecimal.ZERO;
			for (Map.Entry<UUID, List<AssessmentLine>> entry : byArea.entrySet()) {
				BigDecimal scoreSum = BigDecimal.ZERO;
				BigDecimal maxSum = BigDecimal.ZERO;
				for (AssessmentLine line : entry.getValue()) {
					if (line.score() != null && line.maxScore() != null && line.maxScore().signum() > 0) {
						scoreSum = scoreSum.add(line.score());
						maxSum = maxSum.add(line.maxScore());
					}
				}
				BigDecimal percent = percent(scoreSum, maxSum);
				areas.add(new AreaReport(
						entry.getKey(),
						areaNames.get(entry.getKey()),
						percent,
						levelFor(percent),
						entry.getValue()));
				totalScore = totalScore.add(scoreSum);
				totalMax = totalMax.add(maxSum);
			}

			BigDecimal overallPercent = percent(totalScore, totalMax);

			Map<String, Long> attendanceCounts = new LinkedHashMap<>();
			jdbcTemplate.query(
					"""
					select status, count(*) as total
					from attendance_records
					where learner_id = ? and attendance_date between ? and ?
					group by status
					""",
					rs -> {
						attendanceCounts.put(rs.getString("status"), rs.getLong("total"));
					},
					learnerId,
					term.startsOn(),
					term.endsOn());
			long daysRecorded = attendanceCounts.values().stream().mapToLong(Long::longValue).sum();

			BigDecimal charged = jdbcTemplate.queryForObject(
					"select coalesce(sum(amount), 0) from fee_charges where learner_id = ?",
					BigDecimal.class,
					learnerId);
			BigDecimal paid = jdbcTemplate.queryForObject(
					"select coalesce(sum(amount), 0) from payments where learner_id = ?",
					BigDecimal.class,
					learnerId);
			BigDecimal feeBalance = (charged == null ? BigDecimal.ZERO : charged)
					.subtract(paid == null ? BigDecimal.ZERO : paid);

			return new ReportCardView(
					learner.id(),
					learner.name(),
					learner.admissionNumber(),
					school.name(),
					school.logoUrl(),
					school.brandingColor(),
					term.name(),
					term.yearName(),
					term.startsOn(),
					term.endsOn(),
					areas.size(),
					areas,
					overallPercent,
					levelFor(overallPercent),
					new AttendanceSummary(
							daysRecorded,
							attendanceCounts.getOrDefault("PRESENT", 0L) + attendanceCounts.getOrDefault("LATE", 0L),
							attendanceCounts.getOrDefault("ABSENT", 0L),
							attendanceCounts.getOrDefault("EXCUSED", 0L)),
					feeBalance,
					Instant.now());
		});
	}

	private static BigDecimal percent(BigDecimal score, BigDecimal max) {
		if (max == null || max.signum() <= 0) {
			return BigDecimal.ZERO;
		}
		return score.multiply(BigDecimal.valueOf(100))
				.divide(max, 1, RoundingMode.HALF_UP);
	}

	static String levelFor(BigDecimal percent) {
		if (percent == null) {
			return null;
		}
		double value = percent.doubleValue();
		if (value >= 80) {
			return "EE";
		}
		if (value >= 65) {
			return "ME";
		}
		if (value >= 50) {
			return "AE";
		}
		return "BE";
	}

	private record LearnerRow(UUID id, String admissionNumber, String name) {
	}

	private record TermRow(UUID id, String name, String yearName, LocalDate startsOn, LocalDate endsOn) {
	}

	private record SchoolRow(String name, String logoUrl, String brandingColor) {
	}

	public record AssessmentLine(UUID learningAreaId, String learningAreaName, String assessmentName,
			BigDecimal score, BigDecimal maxScore, String level) {
	}

	public record AreaReport(UUID learningAreaId, String learningAreaName, BigDecimal averagePercent,
			String level, List<AssessmentLine> assessments) {
	}

	public record AttendanceSummary(long daysRecorded, long present, long absent, long excused) {
	}

	public record ReportCardView(UUID learnerId, String learnerName, String admissionNumber, String schoolName,
			String schoolLogoUrl, String brandingColor, String termName, String academicYearName,
			LocalDate termStartsOn, LocalDate termEndsOn, int learningAreaCount, List<AreaReport> areas,
			BigDecimal overallPercent, String overallLevel, AttendanceSummary attendance,
			BigDecimal feesBalance, Instant generatedAt) {
	}

}
