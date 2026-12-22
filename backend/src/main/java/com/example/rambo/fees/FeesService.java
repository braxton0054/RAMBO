package com.example.rambo.fees;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.rambo.shared.ApiException;
import com.example.rambo.shared.AuditLogger;
import com.example.rambo.tenant.SchoolAccessService.SchoolContext;
import com.example.rambo.tenant.TenantDatabase;

@Service
public class FeesService {

	private final JdbcTemplate jdbcTemplate;
	private final TenantDatabase tenantDatabase;
	private final AuditLogger auditLogger;

	public FeesService(JdbcTemplate jdbcTemplate, TenantDatabase tenantDatabase, AuditLogger auditLogger) {
		this.jdbcTemplate = jdbcTemplate;
		this.tenantDatabase = tenantDatabase;
		this.auditLogger = auditLogger;
	}

	public List<FeeItemView> feeItems(SchoolContext context) {
		return tenantDatabase.inTenant(context.schoolId(), () -> jdbcTemplate.query(
				"select id, name, amount, active from fee_items order by name",
				(rs, rowNum) -> new FeeItemView(
						rs.getObject("id", UUID.class),
						rs.getString("name"),
						rs.getBigDecimal("amount"),
						rs.getBoolean("active"))));
	}

	@Transactional
	public FeeItemView createFeeItem(SchoolContext context, CreateFeeItemCommand command) {
		requireFinance(context);
		FeeItemView item = tenantDatabase.inTenant(context.schoolId(), () -> jdbcTemplate.queryForObject(
				"""
				insert into fee_items (school_id, name, amount)
				values (?, ?, ?)
				returning id, name, amount, active
				""",
				(rs, rowNum) -> new FeeItemView(
						rs.getObject("id", UUID.class),
						rs.getString("name"),
						rs.getBigDecimal("amount"),
						rs.getBoolean("active")),
				context.schoolId(),
				command.name().trim(),
				command.amount()));
		auditLogger.log(context.principal().userId(), context.schoolId(), "FEE_ITEM_CREATED", "fee_item",
				item.id().toString());
		return item;
	}

	@Transactional
	public ChargeView createCharge(SchoolContext context, CreateChargeCommand command) {
		requireFinance(context);
		if (command.amount() == null || command.amount().signum() <= 0) {
			throw ApiException.badRequest("INVALID_AMOUNT", "Charge amount must be greater than zero.");
		}
		ChargeView charge = tenantDatabase.inTenant(context.schoolId(), () -> {
			requireLearner(command.learnerId());
			if (command.termId() != null) {
				Integer terms = jdbcTemplate.queryForObject(
						"select count(*) from terms where id = ?",
						Integer.class,
						command.termId());
				if (terms == null || terms == 0) {
					throw ApiException.badRequest("TERM_NOT_FOUND", "Academic term not found.");
				}
			}
			return jdbcTemplate.queryForObject(
					"""
					insert into fee_charges (school_id, learner_id, term_id, fee_item_id, description, amount, created_by)
					values (?, ?, ?, ?, ?, ?, ?)
					returning id, description, amount, created_at
					""",
					(rs, rowNum) -> new ChargeView(
							rs.getObject("id", UUID.class),
							rs.getString("description"),
							rs.getBigDecimal("amount"),
							BigDecimal.ZERO,
							rs.getBigDecimal("amount"),
							rs.getObject("created_at", OffsetDateTime.class).toInstant()),
					context.schoolId(),
					command.learnerId(),
					command.termId(),
					command.feeItemId(),
					command.description().trim(),
					command.amount(),
					context.principal().userId());
		});
		auditLogger.log(context.principal().userId(), context.schoolId(), "FEE_CHARGE_CREATED", "fee_charge",
				charge.id().toString());
		return charge;
	}

	public StatementView statement(SchoolContext context, UUID learnerId) {
		return tenantDatabase.inTenant(context.schoolId(), () -> buildStatement(learnerId));
	}

	@Transactional
	public ReceiptView recordPayment(SchoolContext context, RecordPaymentCommand command) {
		requireFinance(context);
		if (command.amount() == null || command.amount().signum() <= 0) {
			throw ApiException.badRequest("INVALID_AMOUNT", "Payment amount must be greater than zero.");
		}
		ReceiptView receipt = tenantDatabase.inTenant(context.schoolId(), () -> {
			requireLearner(command.learnerId());
			String reference = command.reference() == null || command.reference().isBlank()
					? null
					: command.reference().trim();
			if (reference != null) {
				Integer duplicate = jdbcTemplate.queryForObject(
						"select count(*) from payments where reference = ?",
						Integer.class,
						reference);
				if (duplicate != null && duplicate > 0) {
					throw ApiException.conflict("DUPLICATE_PAYMENT",
							"A payment with that reference has already been recorded.");
				}
			}

			UUID paymentId;
			try {
				paymentId = jdbcTemplate.queryForObject(
						"""
						insert into payments (school_id, learner_id, amount, method, reference, received_by)
						values (?, ?, ?, ?, ?, ?)
						returning id
						""",
						UUID.class,
						context.schoolId(),
						command.learnerId(),
						command.amount(),
						command.method(),
						reference,
						context.principal().userId());
			}
			catch (DuplicateKeyException ex) {
				throw ApiException.conflict("DUPLICATE_PAYMENT",
						"A payment with that reference has already been recorded.");
			}

			BigDecimal remaining = command.amount();
			List<OutstandingCharge> charges = jdbcTemplate.query(
					"""
					select c.id, c.description,
					       c.amount - coalesce((select sum(a.amount) from payment_allocations a where a.charge_id = c.id), 0) as outstanding
					from fee_charges c
					where c.learner_id = ?
					order by c.created_at
					for update
					""",
					(rs, rowNum) -> new OutstandingCharge(
							rs.getObject("id", UUID.class),
							rs.getString("description"),
							rs.getBigDecimal("outstanding")),
					command.learnerId());

			List<AllocationView> allocations = new ArrayList<>();
			for (OutstandingCharge charge : charges) {
				if (remaining.signum() <= 0) {
					break;
				}
				if (charge.outstanding() == null || charge.outstanding().signum() <= 0) {
					continue;
				}
				BigDecimal allocated = charge.outstanding().min(remaining);
				jdbcTemplate.update(
						"insert into payment_allocations (school_id, payment_id, charge_id, amount) values (?, ?, ?, ?)",
						context.schoolId(),
						paymentId,
						charge.id(),
						allocated);
				allocations.add(new AllocationView(charge.id(), charge.description(), allocated));
				remaining = remaining.subtract(allocated);
			}

			Integer sequence = jdbcTemplate.queryForObject(
					"update schools set receipt_seq = receipt_seq + 1 where id = ? returning receipt_seq",
					Integer.class,
					context.schoolId());
			String receiptNumber = String.format("RCPT-%06d", sequence);
			jdbcTemplate.update(
					"insert into receipts (school_id, payment_id, receipt_number) values (?, ?, ?)",
					context.schoolId(),
					paymentId,
					receiptNumber);

			auditLogger.log(context.principal().userId(), context.schoolId(), "PAYMENT_RECORDED", "payment",
					paymentId.toString());

			return new ReceiptView(
					paymentId,
					receiptNumber,
					command.learnerId(),
					command.amount(),
					command.method(),
					reference,
					command.amount().subtract(remaining),
					remaining,
					allocations,
					Instant.now());
		});
		return receipt;
	}

	public List<ReceiptView> recentPayments(SchoolContext context) {
		return tenantDatabase.inTenant(context.schoolId(), () -> {
			List<PaymentRow> payments = jdbcTemplate.query(
					"""
					select p.id, p.learner_id, l.first_name, l.last_name, p.amount, p.method, p.reference,
					       p.paid_at, r.receipt_number
					from payments p
					join learners l on l.id = p.learner_id
					left join receipts r on r.payment_id = p.id
					order by p.paid_at desc
					limit 50
					""",
					(rs, rowNum) -> new PaymentRow(
							rs.getObject("id", UUID.class),
							rs.getObject("learner_id", UUID.class),
							rs.getString("first_name") + " " + rs.getString("last_name"),
							rs.getBigDecimal("amount"),
							rs.getString("method"),
							rs.getString("reference"),
							rs.getObject("paid_at", OffsetDateTime.class).toInstant(),
							rs.getString("receipt_number")));
			Map<UUID, List<AllocationView>> allocationsByPayment = new LinkedHashMap<>();
			jdbcTemplate.query(
					"""
					select a.payment_id, a.charge_id, c.description, a.amount
					from payment_allocations a
					join fee_charges c on c.id = a.charge_id
					order by a.created_at
					""",
					rs -> {
						allocationsByPayment
								.computeIfAbsent(rs.getObject("payment_id", UUID.class), key -> new ArrayList<>())
								.add(new AllocationView(
										rs.getObject("charge_id", UUID.class),
										rs.getString("description"),
										rs.getBigDecimal("amount")));
					});
			return payments.stream()
					.map(payment -> {
						List<AllocationView> allocations = allocationsByPayment.getOrDefault(payment.id(), List.of());
						BigDecimal allocated = allocations.stream()
								.map(AllocationView::amount)
								.reduce(BigDecimal.ZERO, BigDecimal::add);
						return new ReceiptView(
								payment.id(),
								payment.receiptNumber(),
								payment.learnerId(),
								payment.amount(),
								payment.method(),
								payment.reference(),
								allocated,
								payment.amount().subtract(allocated),
								allocations,
								payment.paidAt());
					})
					.toList();
		});
	}

	private StatementView buildStatement(UUID learnerId) {
		List<LearnerRow> learners = jdbcTemplate.query(
				"select id, admission_number, first_name, last_name from learners where id = ?",
				(rs, rowNum) -> new LearnerRow(
						rs.getObject("id", UUID.class),
						rs.getString("admission_number"),
						rs.getString("first_name") + " " + rs.getString("last_name")),
				learnerId);
		LearnerRow learner = learners.stream().findFirst()
				.orElseThrow(() -> ApiException.notFound("LEARNER_NOT_FOUND", "Learner not found."));

		List<ChargeView> charges = jdbcTemplate.query(
				"""
				select c.id, c.description, c.amount,
				       coalesce((select sum(a.amount) from payment_allocations a where a.charge_id = c.id), 0) as paid,
				       c.created_at
				from fee_charges c
				where c.learner_id = ?
				order by c.created_at
				""",
				(rs, rowNum) -> {
					BigDecimal amount = rs.getBigDecimal("amount");
					BigDecimal paid = rs.getBigDecimal("paid");
					return new ChargeView(
							rs.getObject("id", UUID.class),
							rs.getString("description"),
							amount,
							paid,
							amount.subtract(paid),
							rs.getObject("created_at", OffsetDateTime.class).toInstant());
				},
				learnerId);

		List<PaymentRow> payments = jdbcTemplate.query(
				"""
				select p.id, p.amount, p.method, p.reference, p.paid_at, r.receipt_number
				from payments p
				left join receipts r on r.payment_id = p.id
				where p.learner_id = ?
				order by p.paid_at
				""",
				(rs, rowNum) -> new PaymentRow(
						rs.getObject("id", UUID.class),
						learnerId,
						null,
						rs.getBigDecimal("amount"),
						rs.getString("method"),
						rs.getString("reference"),
						rs.getObject("paid_at", OffsetDateTime.class).toInstant(),
						rs.getString("receipt_number")),
				learnerId);

		Map<UUID, List<AllocationView>> allocationsByPayment = new LinkedHashMap<>();
		jdbcTemplate.query(
				"""
				select a.payment_id, a.charge_id, c.description, a.amount
				from payment_allocations a
				join fee_charges c on c.id = a.charge_id
				join payments p on p.id = a.payment_id
				where p.learner_id = ?
				order by a.created_at
				""",
				rs -> {
					allocationsByPayment
							.computeIfAbsent(rs.getObject("payment_id", UUID.class), key -> new ArrayList<>())
							.add(new AllocationView(
									rs.getObject("charge_id", UUID.class),
									rs.getString("description"),
									rs.getBigDecimal("amount")));
				},
				learnerId);

		List<PaymentView> paymentViews = payments.stream()
				.map(payment -> new PaymentView(
						payment.id(),
						payment.amount(),
						payment.method(),
						payment.reference(),
						payment.receiptNumber(),
						payment.paidAt(),
						allocationsByPayment.getOrDefault(payment.id(), List.of())))
				.toList();

		BigDecimal totalCharged = charges.stream()
				.map(ChargeView::amount)
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		BigDecimal totalPaid = payments.stream()
				.map(PaymentRow::amount)
				.reduce(BigDecimal.ZERO, BigDecimal::add);

		return new StatementView(
				learner.id(),
				learner.name(),
				learner.admissionNumber(),
				totalCharged,
				totalPaid,
				totalCharged.subtract(totalPaid),
				charges,
				paymentViews);
	}

	private void requireLearner(UUID learnerId) {
		Integer exists = jdbcTemplate.queryForObject(
				"select count(*) from learners where id = ?",
				Integer.class,
				learnerId);
		if (exists == null || exists == 0) {
			throw ApiException.notFound("LEARNER_NOT_FOUND", "Learner not found.");
		}
	}

	private static void requireFinance(SchoolContext context) {
		if (!context.hasAnyRole("SCHOOL_ADMIN", "BURSAR")) {
			throw ApiException.forbidden("PERMISSION_DENIED",
					"Only school administrators and bursars can manage fees and payments.");
		}
	}

	public record CreateFeeItemCommand(String name, BigDecimal amount) {
	}

	public record CreateChargeCommand(UUID learnerId, UUID termId, UUID feeItemId, String description,
			BigDecimal amount) {
	}

	public record RecordPaymentCommand(UUID learnerId, BigDecimal amount, String method, String reference) {
	}

	public record FeeItemView(UUID id, String name, BigDecimal amount, boolean active) {
	}

	public record ChargeView(UUID id, String description, BigDecimal amount, BigDecimal paid,
			BigDecimal outstanding, Instant createdAt) {
	}

	public record AllocationView(UUID chargeId, String chargeDescription, BigDecimal amount) {
	}

	public record ReceiptView(UUID paymentId, String receiptNumber, UUID learnerId, BigDecimal amount,
			String method, String reference, BigDecimal allocated, BigDecimal unallocated,
			List<AllocationView> allocations, Instant paidAt) {
	}

	public record PaymentView(UUID id, BigDecimal amount, String method, String reference,
			String receiptNumber, Instant paidAt, List<AllocationView> allocations) {
	}

	public record StatementView(UUID learnerId, String learnerName, String admissionNumber,
			BigDecimal totalCharged, BigDecimal totalPaid, BigDecimal balance, List<ChargeView> charges,
			List<PaymentView> payments) {
	}

	private record LearnerRow(UUID id, String admissionNumber, String name) {
	}

	private record OutstandingCharge(UUID id, String description, BigDecimal outstanding) {
	}

	private record PaymentRow(UUID id, UUID learnerId, String learnerName, BigDecimal amount, String method,
			String reference, Instant paidAt, String receiptNumber) {
	}

}
