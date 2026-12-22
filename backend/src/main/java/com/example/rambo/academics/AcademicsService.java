package com.example.rambo.academics;

import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.rambo.shared.ApiException;
import com.example.rambo.shared.AuditLogger;
import com.example.rambo.tenant.SchoolAccessService.SchoolContext;
import com.example.rambo.tenant.TenantDatabase;

@Service
public class AcademicsService {

	private final JdbcTemplate jdbcTemplate;
	private final TenantDatabase tenantDatabase;
	private final AuditLogger auditLogger;

	public AcademicsService(JdbcTemplate jdbcTemplate, TenantDatabase tenantDatabase, AuditLogger auditLogger) {
		this.jdbcTemplate = jdbcTemplate;
		this.tenantDatabase = tenantDatabase;
		this.auditLogger = auditLogger;
	}

	public List<AcademicYearView> academicYears(SchoolContext context) {
		return tenantDatabase.inTenant(context.schoolId(), () -> {
			List<TermView> terms = jdbcTemplate.query(
					"""
					select id, academic_year_id, name, sequence, starts_on, ends_on, status
					from terms order by sequence
					""",
					(rs, rowNum) -> new TermView(
							rs.getObject("id", UUID.class),
							rs.getObject("academic_year_id", UUID.class),
							rs.getString("name"),
							rs.getInt("sequence"),
							rs.getObject("starts_on", LocalDate.class),
							rs.getObject("ends_on", LocalDate.class),
							rs.getString("status")));
			Map<UUID, List<TermView>> termsByYear = new LinkedHashMap<>();
			terms.forEach(term -> termsByYear.computeIfAbsent(term.academicYearId(), key -> new ArrayList<>()).add(term));
			return jdbcTemplate.query(
					"""
					select id, name, starts_on, ends_on, status
					from academic_years order by starts_on desc, name desc
					""",
					(rs, rowNum) -> new AcademicYearView(
							rs.getObject("id", UUID.class),
							rs.getString("name"),
							rs.getObject("starts_on", LocalDate.class),
							rs.getObject("ends_on", LocalDate.class),
							rs.getString("status"),
							termsByYear.getOrDefault(rs.getObject("id", UUID.class), List.of())));
		});
	}

	@Transactional
	public AcademicYearView createAcademicYear(SchoolContext context, CreateYearCommand command) {
		requireManager(context);
		validateRange(command.startsOn(), command.endsOn());
		AcademicYearView year = tenantDatabase.inTenant(context.schoolId(), () -> jdbcTemplate.queryForObject(
				"""
				insert into academic_years (school_id, name, starts_on, ends_on)
				values (?, ?, ?, ?)
				returning id, name, starts_on, ends_on, status
				""",
				(rs, rowNum) -> new AcademicYearView(
						rs.getObject("id", UUID.class),
						rs.getString("name"),
						rs.getObject("starts_on", LocalDate.class),
						rs.getObject("ends_on", LocalDate.class),
						rs.getString("status"),
						List.of()),
				context.schoolId(),
				command.name().trim(),
				command.startsOn(),
				command.endsOn()));
		auditLogger.log(context.principal().userId(), context.schoolId(), "ACADEMIC_YEAR_CREATED", "academic_year",
				year.id().toString());
		return year;
	}

	@Transactional
	public TermView createTerm(SchoolContext context, UUID academicYearId, CreateTermCommand command) {
		requireManager(context);
		validateRange(command.startsOn(), command.endsOn());
		TermView term = tenantDatabase.inTenant(context.schoolId(), () -> {
			Integer yearExists = jdbcTemplate.queryForObject(
					"select count(*) from academic_years where id = ?",
					Integer.class,
					academicYearId);
			if (yearExists == null || yearExists == 0) {
				throw ApiException.notFound("ACADEMIC_YEAR_NOT_FOUND", "Academic year not found.");
			}
			return jdbcTemplate.queryForObject(
					"""
					insert into terms (school_id, academic_year_id, name, sequence, starts_on, ends_on)
					values (?, ?, ?, ?, ?, ?)
					returning id, academic_year_id, name, sequence, starts_on, ends_on, status
					""",
					(rs, rowNum) -> new TermView(
							rs.getObject("id", UUID.class),
							rs.getObject("academic_year_id", UUID.class),
							rs.getString("name"),
							rs.getInt("sequence"),
							rs.getObject("starts_on", LocalDate.class),
							rs.getObject("ends_on", LocalDate.class),
							rs.getString("status")),
					context.schoolId(),
					academicYearId,
					command.name().trim(),
					command.sequence(),
					command.startsOn(),
					command.endsOn());
		});
		auditLogger.log(context.principal().userId(), context.schoolId(), "TERM_CREATED", "term", term.id().toString());
		return term;
	}

	public List<ClassView> classes(SchoolContext context) {
		return tenantDatabase.inTenant(context.schoolId(), () -> {
			List<StreamView> streams = jdbcTemplate.query(
					"""
					select st.id, st.class_id, st.name, st.class_teacher_membership_id,
					       m.display_name as class_teacher_name
					from streams st
					left join school_memberships m on m.id = st.class_teacher_membership_id
					order by st.name
					""",
					(rs, rowNum) -> new StreamView(
							rs.getObject("id", UUID.class),
							rs.getObject("class_id", UUID.class),
							rs.getString("name"),
							rs.getObject("class_teacher_membership_id", UUID.class),
							rs.getString("class_teacher_name")));
			Map<UUID, List<StreamView>> streamsByClass = new LinkedHashMap<>();
			streams.forEach(stream -> streamsByClass.computeIfAbsent(stream.classId(), key -> new ArrayList<>()).add(stream));
			return jdbcTemplate.query(
					"""
					select id, name, level, sort_order
					from school_classes order by sort_order, name
					""",
					(rs, rowNum) -> new ClassView(
							rs.getObject("id", UUID.class),
							rs.getString("name"),
							rs.getString("level"),
							rs.getInt("sort_order"),
							streamsByClass.getOrDefault(rs.getObject("id", UUID.class), List.of())));
		});
	}

	@Transactional
	public ClassView createClass(SchoolContext context, CreateClassCommand command) {
		requireManager(context);
		ClassView created = tenantDatabase.inTenant(context.schoolId(), () -> jdbcTemplate.queryForObject(
				"""
				insert into school_classes (school_id, name, level, sort_order)
				values (?, ?, ?, ?)
				returning id, name, level, sort_order
				""",
				(rs, rowNum) -> new ClassView(
						rs.getObject("id", UUID.class),
						rs.getString("name"),
						rs.getString("level"),
						rs.getInt("sort_order"),
						List.of()),
				context.schoolId(),
				command.name().trim(),
				blankToNull(command.level()),
				command.sortOrder()));
		auditLogger.log(context.principal().userId(), context.schoolId(), "CLASS_CREATED", "school_class",
				created.id().toString());
		return created;
	}

	@Transactional
	public StreamView createStream(SchoolContext context, UUID classId, CreateStreamCommand command) {
		requireManager(context);
		StreamView stream = tenantDatabase.inTenant(context.schoolId(), () -> {
			Integer classExists = jdbcTemplate.queryForObject(
					"select count(*) from school_classes where id = ?",
					Integer.class,
					classId);
			if (classExists == null || classExists == 0) {
				throw ApiException.notFound("CLASS_NOT_FOUND", "Class not found.");
			}
			if (command.classTeacherMembershipId() != null) {
				Integer membershipExists = jdbcTemplate.queryForObject(
						"select count(*) from school_memberships where id = ? and status = 'ACTIVE'",
						Integer.class,
						command.classTeacherMembershipId());
				if (membershipExists == null || membershipExists == 0) {
					throw ApiException.badRequest("INVALID_CLASS_TEACHER", "Select an active staff member as class teacher.");
				}
			}
			return jdbcTemplate.queryForObject(
					"""
					insert into streams (school_id, class_id, name, class_teacher_membership_id)
					values (?, ?, ?, ?)
					returning id, class_id, name, class_teacher_membership_id
					""",
					(rs, rowNum) -> new StreamView(
							rs.getObject("id", UUID.class),
							rs.getObject("class_id", UUID.class),
							rs.getString("name"),
							rs.getObject("class_teacher_membership_id", UUID.class),
							null),
					context.schoolId(),
					classId,
					command.name().trim(),
					command.classTeacherMembershipId());
		});
		auditLogger.log(context.principal().userId(), context.schoolId(), "STREAM_CREATED", "stream",
				stream.id().toString());
		return stream;
	}

	public List<LearningAreaView> learningAreas(SchoolContext context) {
		return tenantDatabase.inTenant(context.schoolId(), () -> jdbcTemplate.query(
				"select id, code, name from learning_areas order by name",
				(rs, rowNum) -> new LearningAreaView(
						rs.getObject("id", UUID.class),
						rs.getString("code"),
						rs.getString("name"))));
	}

	@Transactional
	public LearningAreaView createLearningArea(SchoolContext context, CreateLearningAreaCommand command) {
		requireManager(context);
		LearningAreaView area = tenantDatabase.inTenant(context.schoolId(), () -> jdbcTemplate.queryForObject(
				"""
				insert into learning_areas (school_id, code, name)
				values (?, ?, ?)
				returning id, code, name
				""",
				(rs, rowNum) -> new LearningAreaView(
						rs.getObject("id", UUID.class),
						rs.getString("code"),
						rs.getString("name")),
				context.schoolId(),
				command.code().trim().toUpperCase(),
				command.name().trim()));
		auditLogger.log(context.principal().userId(), context.schoolId(), "LEARNING_AREA_CREATED", "learning_area",
				area.id().toString());
		return area;
	}

	private static void requireManager(SchoolContext context) {
		if (!context.hasAnyRole("SCHOOL_ADMIN")) {
			throw ApiException.forbidden("PERMISSION_DENIED", "Only school administrators can manage academic settings.");
		}
	}

	private static void validateRange(LocalDate startsOn, LocalDate endsOn) {
		if (startsOn == null || endsOn == null) {
			throw ApiException.badRequest("INVALID_DATES", "Start and end dates are required.");
		}
		if (endsOn.isBefore(startsOn)) {
			throw ApiException.badRequest("INVALID_DATES", "End date must be on or after the start date.");
		}
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

	public record CreateYearCommand(String name, LocalDate startsOn, LocalDate endsOn) {
	}

	public record CreateTermCommand(String name, int sequence, LocalDate startsOn, LocalDate endsOn) {
	}

	public record CreateClassCommand(String name, String level, int sortOrder) {
	}

	public record CreateStreamCommand(String name, UUID classTeacherMembershipId) {
	}

	public record CreateLearningAreaCommand(String code, String name) {
	}

	public record AcademicYearView(UUID id, String name, LocalDate startsOn, LocalDate endsOn, String status,
			List<TermView> terms) {
	}

	public record TermView(UUID id, UUID academicYearId, String name, int sequence, LocalDate startsOn,
			LocalDate endsOn, String status) {
	}

	public record ClassView(UUID id, String name, String level, int sortOrder, List<StreamView> streams) {
	}

	public record StreamView(UUID id, UUID classId, String name, UUID classTeacherMembershipId,
			String classTeacherName) {
	}

	public record LearningAreaView(UUID id, String code, String name) {
	}

}
