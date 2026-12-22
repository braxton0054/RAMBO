package com.example.rambo.attendance;

import java.time.LocalDate;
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
public class AttendanceService {

	private static final List<String> STATUSES = List.of("PRESENT", "ABSENT", "LATE", "EXCUSED");

	private final JdbcTemplate jdbcTemplate;
	private final TenantDatabase tenantDatabase;
	private final AuditLogger auditLogger;

	public AttendanceService(JdbcTemplate jdbcTemplate, TenantDatabase tenantDatabase, AuditLogger auditLogger) {
		this.jdbcTemplate = jdbcTemplate;
		this.tenantDatabase = tenantDatabase;
		this.auditLogger = auditLogger;
	}

	public AttendanceDay day(SchoolContext context, LocalDate date) {
		return tenantDatabase.inTenant(context.schoolId(), () -> {
			List<AttendanceEntry> entries = jdbcTemplate.query(
					"""
					select a.id, a.learner_id, l.admission_number, l.first_name, l.last_name,
					       a.status, a.note, a.updated_at
					from attendance_records a
					join learners l on l.id = a.learner_id
					where a.attendance_date = ?
					order by l.first_name, l.last_name
					""",
					(rs, rowNum) -> new AttendanceEntry(
							rs.getObject("id", UUID.class),
							rs.getObject("learner_id", UUID.class),
							rs.getString("admission_number"),
							rs.getString("first_name") + " " + rs.getString("last_name"),
							rs.getString("status"),
							rs.getString("note"),
							rs.getObject("updated_at", java.time.OffsetDateTime.class).toInstant()),
					date);
			long present = entries.stream().filter(e -> "PRESENT".equals(e.status()) || "LATE".equals(e.status())).count();
			long absent = entries.stream().filter(e -> "ABSENT".equals(e.status())).count();
			long excused = entries.stream().filter(e -> "EXCUSED".equals(e.status())).count();
			return new AttendanceDay(date, entries.size(), present, absent, excused, entries);
		});
	}

	@Transactional
	public AttendanceDay record(SchoolContext context, LocalDate date, List<EntryInput> entries) {
		if (!context.hasAnyRole("SCHOOL_ADMIN", "TEACHER", "HEADTEACHER")) {
			throw ApiException.forbidden("PERMISSION_DENIED", "Only school administrators and teachers can record attendance.");
		}
		if (date == null) {
			throw ApiException.badRequest("INVALID_DATE", "Attendance date is required.");
		}
		if (date.isAfter(LocalDate.now())) {
			throw ApiException.badRequest("INVALID_DATE", "Attendance cannot be recorded for a future date.");
		}
		if (entries == null || entries.isEmpty()) {
			throw ApiException.badRequest("EMPTY_ATTENDANCE", "Enter at least one learner.");
		}
		tenantDatabase.inTenant(context.schoolId(), () -> {
			for (EntryInput entry : entries) {
				if (!STATUSES.contains(entry.status())) {
					throw ApiException.badRequest("INVALID_STATUS", "Status must be PRESENT, ABSENT, LATE or EXCUSED.");
				}
				Integer learnerExists = jdbcTemplate.queryForObject(
						"select count(*) from learners where id = ? and status = 'ACTIVE'",
						Integer.class,
						entry.learnerId());
				if (learnerExists == null || learnerExists == 0) {
					throw ApiException.badRequest("LEARNER_NOT_FOUND", "One of the learners was not found.");
				}
				jdbcTemplate.update(
						"""
						insert into attendance_records (school_id, learner_id, attendance_date, status, note, recorded_by)
						values (?, ?, ?, ?, ?, ?)
						on conflict (school_id, learner_id, attendance_date) do update
						set status = excluded.status, note = excluded.note,
						    recorded_by = excluded.recorded_by, updated_at = now()
						""",
						context.schoolId(),
						entry.learnerId(),
						date,
						entry.status(),
						entry.note(),
						context.principal().userId());
			}
			return null;
		});
		auditLogger.log(context.principal().userId(), context.schoolId(), "ATTENDANCE_RECORDED", "attendance",
				date.toString());
		return day(context, date);
	}

	public record EntryInput(UUID learnerId, String status, String note) {
	}

	public record AttendanceEntry(UUID id, UUID learnerId, String admissionNumber, String learnerName,
			String status, String note, java.time.Instant updatedAt) {
	}

	public record AttendanceDay(LocalDate date, int recorded, long present, long absent, long excused,
			List<AttendanceEntry> entries) {
	}

}
