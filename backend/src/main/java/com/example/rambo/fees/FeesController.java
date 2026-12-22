package com.example.rambo.fees;

import java.math.BigDecimal;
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

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/school")
public class FeesController {

	private static final List<String> METHODS = List.of("CASH", "BANK", "MPESA", "PAYPAL", "CHEQUE", "OTHER");

	private final FeesService feesService;
	private final SchoolAccessService schoolAccessService;

	public FeesController(FeesService feesService, SchoolAccessService schoolAccessService) {
		this.feesService = feesService;
		this.schoolAccessService = schoolAccessService;
	}

	@GetMapping("/fee-items")
	public List<FeesService.FeeItemView> feeItems(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader) {
		return feesService.feeItems(schoolAccessService.resolve(principal, schoolHeader));
	}

	@PostMapping("/fee-items")
	public FeesService.FeeItemView createFeeItem(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@Valid @RequestBody CreateFeeItemRequest request) {
		return feesService.createFeeItem(
				schoolAccessService.resolve(principal, schoolHeader),
				new FeesService.CreateFeeItemCommand(request.name(), request.amount()));
	}

	@PostMapping("/fee-charges")
	public FeesService.ChargeView createCharge(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@Valid @RequestBody CreateChargeRequest request) {
		return feesService.createCharge(
				schoolAccessService.resolve(principal, schoolHeader),
				new FeesService.CreateChargeCommand(
						request.learnerId(),
						request.termId(),
						request.feeItemId(),
						request.description(),
						request.amount()));
	}

	@GetMapping("/learners/{learnerId}/statement")
	public FeesService.StatementView statement(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@PathVariable UUID learnerId) {
		return feesService.statement(schoolAccessService.resolve(principal, schoolHeader), learnerId);
	}

	@PostMapping("/payments")
	public FeesService.ReceiptView recordPayment(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader,
			@Valid @RequestBody RecordPaymentRequest request) {
		String method = request.method() == null ? "" : request.method().trim().toUpperCase();
		if (!METHODS.contains(method)) {
			throw com.example.rambo.shared.ApiException.badRequest("INVALID_METHOD",
					"Payment method must be one of " + String.join(", ", METHODS) + ".");
		}
		return feesService.recordPayment(
				schoolAccessService.resolve(principal, schoolHeader),
				new FeesService.RecordPaymentCommand(
						request.learnerId(),
						request.amount(),
						method,
						request.reference()));
	}

	@GetMapping("/payments")
	public List<FeesService.ReceiptView> payments(@AuthenticationPrincipal AuthPrincipal principal,
			@RequestHeader(value = "X-School-Id", required = false) String schoolHeader) {
		return feesService.recentPayments(schoolAccessService.resolve(principal, schoolHeader));
	}

	public record CreateFeeItemRequest(
			@NotBlank(message = "Fee item name is required") @Size(max = 120) String name,
			@NotNull(message = "Amount is required") @DecimalMin(value = "0", message = "Amount cannot be negative") BigDecimal amount) {
	}

	public record CreateChargeRequest(
			@NotNull(message = "Learner is required") UUID learnerId,
			UUID termId,
			UUID feeItemId,
			@NotBlank(message = "Description is required") @Size(max = 200) String description,
			@NotNull(message = "Amount is required") @DecimalMin(value = "0.01", message = "Amount must be greater than zero") BigDecimal amount) {
	}

	public record RecordPaymentRequest(
			@NotNull(message = "Learner is required") UUID learnerId,
			@NotNull(message = "Amount is required") @DecimalMin(value = "0.01", message = "Amount must be greater than zero") BigDecimal amount,
			@NotBlank(message = "Payment method is required") String method,
			@Size(max = 120) String reference) {
	}

}
