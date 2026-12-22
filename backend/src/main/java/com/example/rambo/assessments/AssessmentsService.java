package com.example.rambo.assessments;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.rambo.shared.ApiException;
import com.example.rambo.shared.AuditLogger;
import com.example.rambo.tenant.SchoolAccessService.SchoolContext;
import com.example.rambo.tenant.TenantDatabase;

@Service
public class AssessmentsService {

	private final JdbcTemplate jdbcTemplate;
	private final TenantDatabase tenantDatabase;
	private final AuditLogger auditLogger;

	public AssessmentsService(JdbcTemplate jdbcTemplate, TenantDatabase tenantDatabase, AuditLogger auditLogger) {
		this.jdbcTemplate = jdbcTemplate;
		this.tenantDatabase = tenantDatabase;
		this.auditLogger = auditLogger;
	}

	public List<AssessmentView> assessments(SchoolContext context, UUID termId, UUID classId) {
		return tenantDatabase.inTenant(context.schoolId(), () -> {
			StringBuilder sql = new StringBuilder("""
					select a.id, a.name, a.assessment_type, a.max_score, a.status, a.term_id, a.class_id,
					       a.stream_id, a.learning_area_id, la.name as learning_area_name,
					       c.name as class_name, st.name as stream_name, t.name as term_name,
					       (select count(*) from assessment_results r where r.assessment_id = a.id) as result_count
					from assessments a
					join learning_areas la on la.id = a.learning_area_id
					join school_classes c on c.id = a.class_id
					join terms t on t.id = a.term_id
					left join streams st on st.id = a.stream_id
					where 1 = 1
					""");
			List<Object> args = new java.util.ArrayList<>();
			if (termId != null) {
				sql.append(" and a.term_id = ?");
				args.add(termId);
			}
			if (classId != null) {
				sql.append(" and a.class_id = ?");
				args.add(classId);
			}
			sql.append(" order by a.created_at desc");
			return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> mapAssessment(rs), args.toArray());
		});
	}

	public AssessmentDetail detail(SchoolContext context, UUID assessmentId) {
		return tenantDatabase.inTenant(context.schoolId(), () -> {
			AssessmentView assessment = jdbcTemplate.query(
					"""
					select a.id, a.name, a.assessment_type, a.max_score, a.status, a.term_id, a.class_id,
					       a.stream_id, a.learning_area_id, la.name as learning_area_name,
					       c.name as class_name, st.name as stream_name, t.name as term_name,
					       (select count(*) from assessment_results r where r.assessment_id = a.id) as result_count
					from assessments a
					join learning_areas la on la.id = a.learning_area_id
					join school_classes c on c.id = a.class_id
					join terms t on t.id = a.term_id
					left join streams st on st.id = a.stream_id
					where a.id = ?
					""",
					(rs, rowNum) -> mapAssessment(rs),
					assessmentId).stream().findFirst()
					.orElseThrow(() -> ApiException.notFound("ASSESSMENT_NOT_FOUND", "Assessment not found."));
			List<ResultView> results = jdbcTemplate.query(
					"""
					select r.id, r.learner_id, l.admission_number, l.first_name, l.last_name,
					       r.score, r.level, r.comment
					from assessment_results r
					join learners l on l.id = r.learner_id
					where r.assessment_id = ?
					order by l.first_name, l.last_name
					""",
					(rs, rowNum) -> new ResultView(
							rs.getObject("id", UUID.class),
							rs.getObject("learner_id", UUID.class),
							rs.getString("admission_number"),
							rs.getString("first_name") + " " + rs.getString("last_name"),
							rs.getBigDecimal("score"),
							rs.getString("level"),
							rs.getString("comment")),
					assessmentId);
			return new AssessmentDetail(assessment, results);
		});
	}

	@Transactional
	public AssessmentView create(SchoolContext context, CreateAssessmentCommand command) {
		requireTeacherOrAdmin(context);
		if (command.maxScore() != null && command.maxScore().signum() <= 0) {
			throw ApiException.badRequest("INVALID_MAX_SCORE", "Maximum score must be greater than zero.");
		}
		AssessmentView created = tenantDatabase.inTenant(context.schoolId(), () -> {
			requireRow("select count(*) from terms where id = ?", command.termId(), "TERM_NOT_FOUND",
					"Academic term not found.");
			requireRow("select count(*) from school_classes where id = ?", command.classId(), "CLASS_NOT_FOUND",
					"Class not found.");
			requireRow("select count(*) from learning_areas where id = ?", command.learningAreaId(),
					"LEARNING_AREA_NOT_FOUND", "Learning area not found.");
			if (command.streamId() != null) {
				requireRow("select count(*) from streams where id = ? and class_id = ?", command.streamId(),
						"STREAM_NOT_FOUND", "Stream not found in that class.", command.classId());
			}
			return jdbcTemplate.queryForObject(
					"""
					insert into assessments (school_id, term_id, class_id, stream_id, learning_area_id, name,
						assessment_type, max_score, created_by)
					values (?, ?, ?, ?, ?, ?, ?, ?, ?)
					returning id, name, assessment_type, max_score, status, term_id, class_id, stream_id,
					          learning_area_id, null::text as learning_area_name, null::text as class_name,
					          null::text as stream_name, null::text as term_name, 0 as result_count
					""",
					(rs, rowNum) -> mapAssessment(rs),
					context.schoolId(),
					command.termId(),
					command.classId(),
					command.streamId(),
					command.learningAreaId(),
					command.name().trim(),
					command.assessmentType(),
					command.maxScore() == null ? new BigDecimal("100") : command.maxScore(),
					context.principal().userId());
		});
		auditLogger.log(context.principal().userId(), context.schoolId(), "ASSESSMENT_CREATED", "assessment",
				created.id().toString());
		return created;
	}

	@Transactional
	public AssessmentDetail recordResults(SchoolContext context, UUID assessmentId, List<ResultInput> results) {
		requireTeacherOrAdmin(context);
		return tenantDatabase.inTenant(context.schoolId(), () -> {
			AssessmentRow assessment = requireAssessment(assessmentId);
			if (!"DRAFT".equals(assessment.status())) {
				throw ApiException.conflict("ASSESSMENT_LOCKED",
						"Results can only be edited while the assessment is a draft.");
			}
			for (ResultInput input : results) {
				if (input.score() != null) {
					if (input.score().signum() < 0 || input.score().compareTo(assessment.maxScore()) > 0) {
						throw ApiException.badRequest("INVALID_SCORE",
								"Score must be between 0 and " + assessment.maxScore() + ".");
					}
				}
				if (input.level() != null && !List.of("EE", "ME", "AE", "BE").contains(input.level())) {
					throw ApiException.badRequest("INVALID_LEVEL", "Level must be EE, ME, AE or BE.");
				}
				Integer learnerExists = jdbcTemplate.queryForObject(
						"select count(*) from learners where id = ? and status = 'ACTIVE'",
						Integer.class,
						input.learnerId());
				if (learnerExists == null || learnerExists == 0) {
					throw ApiException.badRequest("LEARNER_NOT_FOUND", "One of the learners was not found.");
				}
			}
			for (ResultInput input : results) {
				jdbcTemplate.update(
						"""
						insert into assessment_results (school_id, assessment_id, learner_id, score, level, comment, recorded_by)
						values (?, ?, ?, ?, ?, ?, ?)
						on conflict (school_id, assessment_id, learner_id) do update
						set score = excluded.score, level = excluded.level, comment = excluded.comment,
						    recorded_by = excluded.recorded_by, updated_at = now()
						""",
						context.schoolId(),
						assessmentId,
						input.learnerId(),
						input.score(),
						input.level(),
						input.comment(),
						context.principal().userId());
			}
			return detailInTenant(assessmentId);
		});
	}

	@Transactional
	public AssessmentView submit(SchoolContext context, UUID assessmentId) {
		requireTeacherOrAdmin(context);
		return transition(context, assessmentId, "DRAFT", "SUBMITTED",
				"set status = 'SUBMITTED', submitted_at = now(), updated_at = now()",
				"ASSESSMENT_SUBMITTED");
	}

	@Transactional
	public AssessmentView approve(SchoolContext context, UUID assessmentId) {
		requireAdmin(context);
		return transition(context, assessmentId, "SUBMITTED", "APPROVED",
				"set status = 'APPROVED', approved_by = '" + context.principal().userId()
						+ "', approved_at = now(), updated_at = now()",
				"ASSESSMENT_APPROVED");
	}

	@Transactional
	public AssessmentView publish(SchoolContext context, UUID assessmentId) {
		requireAdmin(context);
		return transition(context, assessmentId, "APPROVED", "PUBLISHED",
				"set status = 'PUBLISHED', published_at = now(), updated_at = now()",
				"ASSESSMENT_PUBLISHED");
	}

	private AssessmentView transition(SchoolContext context, UUID assessmentId, String expectedStatus,
			String newStatus, String setClause, String auditAction) {
		AssessmentView updated = tenantDatabase.inTenant(context.schoolId(), () -> {
			AssessmentRow assessment = requireAssessment(assessmentId);
			if (!expectedStatus.equals(assessment.status())) {
				throw ApiException.conflict("INVALID_STATE",
						"Assessment must be " + expectedStatus + " before it can become " + newStatus + ".");
			}
			jdbcTemplate.update("update assessments " + setClause + " where id = ?", assessmentId);
			return detailInTenant(assessmentId).assessment();
		});
		auditLogger.log(context.principal().userId(), context.schoolId(), auditAction, "assessment",
				assessmentId.toString());
		return updated;
	}

	private AssessmentDetail detailInTenant(UUID assessmentId) {
		AssessmentView assessment = jdbcTemplate.query(
				"""
				select a.id, a.name, a.assessment_type, a.max_score, a.status, a.term_id, a.class_id,
				       a.stream_id, a.learning_area_id, la.name as learning_area_name,
				       c.name as class_name, st.name as stream_name, t.name as term_name,
				       (select count(*) from assessment_results r where r.assessment_id = a.id) as result_count
				from assessments a
				join learning_areas la on la.id = a.learning_area_id
				join school_classes c on c.id = a.class_id
				join terms t on t.id = a.term_id
				left join streams st on st.id = a.stream_id
				where a.id = ?
				""",
				(rs, rowNum) -> mapAssessment(rs),
				assessmentId).stream().findFirst()
				.orElseThrow(() -> ApiException.notFound("ASSESSMENT_NOT_FOUND", "Assessment not found."));
		List<ResultView> results = jdbcTemplate.query(
				"""
				select r.id, r.learner_id, l.admission_number, l.first_name, l.last_name,
				       r.score, r.level, r.comment
				from assessment_results r
				join learners l on l.id = r.learner_id
				where r.assessment_id = ?
				order by l.first_name, l.last_name
				""",
				(rs, rowNum) -> new ResultView(
						rs.getObject("id", UUID.class),
						rs.getObject("learner_id", UUID.class),
						rs.getString("admission_number"),
						rs.getString("first_name") + " " + rs.getString("last_name"),
						rs.getBigDecimal("score"),
						rs.getString("level"),
						rs.getString("comment")),
				assessmentId);
		return new AssessmentDetail(assessment, results);
	}

	private AssessmentRow requireAssessment(UUID assessmentId) {
		return jdbcTemplate.query(
				"select id, status, max_score from assessments where id = ?",
				(rs, rowNum) -> new AssessmentRow(
						rs.getObject("id", UUID.class),
						rs.getString("status"),
						rs.getBigDecimal("max_score")),
				assessmentId).stream().findFirst()
				.orElseThrow(() -> ApiException.notFound("ASSESSMENT_NOT_FOUND", "Assessment not found."));
	}

	private void requireRow(String sql, UUID id, String code, String message, Object... extraArgs) {
		Object[] args = new Object[extraArgs.length + 1];
		args[0] = id;
		System.arraycopy(extraArgs, 0, args, 1, extraArgs.length);
		Integer count = jdbcTemplate.queryForObject(sql, Integer.class, args);
		if (count == null || count == 0) {
			throw ApiException.badRequest(code, message);
		}
	}

	private static void requireTeacherOrAdmin(SchoolContext context) {
		if (!context.hasAnyRole("SCHOOL_ADMIN", "TEACHER")) {
			throw ApiException.forbidden("PERMISSION_DENIED",
					"Only school administrators and teachers can manage assessments.");
		}
	}

	private static void requireAdmin(SchoolContext context) {
		if (!context.hasAnyRole("SCHOOL_ADMIN")) {
			throw ApiException.forbidden("PERMISSION_DENIED",
					"Only school administrators can approve or publish assessments.");
		}
	}

	private static AssessmentView mapAssessment(ResultSet rs) throws SQLException {
		return new AssessmentView(
				rs.getObject("id", UUID.class),
				rs.getString("name"),
				rs.getString("assessment_type"),
				rs.getBigDecimal("max_score"),
				rs.getString("status"),
				rs.getObject("term_id", UUID.class),
				rs.getString("term_name"),
				rs.getObject("class_id", UUID.class),
				rs.getString("class_name"),
				rs.getObject("stream_id", UUID.class),
				rs.getString("stream_name"),
				rs.getObject("learning_area_id", UUID.class),
				rs.getString("learning_area_name"),
				rs.getInt("result_count"));
	}

	private record AssessmentRow(UUID id, String status, BigDecimal maxScore) {
	}

	public record CreateAssessmentCommand(UUID termId, UUID classId, UUID streamId, UUID learningAreaId,
			String name, String assessmentType, BigDecimal maxScore) {
	}

	public record ResultInput(UUID learnerId, BigDecimal score, String level, String comment) {
	}

	public record AssessmentView(UUID id, String name, String assessmentType, BigDecimal maxScore, String status,
			UUID termId, String termName, UUID classId, String className, UUID streamId, String streamName,
			UUID learningAreaId, String learningAreaName, int resultCount) {
	}

	public record ResultView(UUID id, UUID learnerId, String admissionNumber, String learnerName,
			BigDecimal score, String level, String comment) {
	}

	public record AssessmentDetail(AssessmentView assessment, List<ResultView> results) {
	}

}
