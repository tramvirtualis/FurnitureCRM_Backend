package com.mocan.crm.payment;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mocan.crm.auth.CurrentUser;
import com.mocan.crm.auth.UserService;
import com.mocan.crm.common.error.BusinessException;
import com.mocan.crm.order.OrderService;
import com.mocan.crm.order.OrderStatus;
import com.mocan.crm.order.dto.PayableOrder;
import com.mocan.crm.payment.dto.OrderPaymentsResponse;
import com.mocan.crm.payment.dto.PaymentRequest;
import com.mocan.crm.payment.dto.PaymentResponse;

import lombok.RequiredArgsConstructor;

/**
 * Thu tiền và hoàn tiền cho đơn hàng. Số đã thu = tổng phiếu thu - tổng phiếu hoàn, bỏ qua phiếu đã bị đảo;
 * luôn nằm trong khoảng 0 đến tổng tiền đơn. Phiếu không bao giờ bị sửa hay xóa, ghi sai thì đảo bằng phiếu VOID.
 * Phạm vi dữ liệu theo đơn hàng: đơn ngoài phạm vi trả ORDER_NOT_FOUND.
 */
@Service
@RequiredArgsConstructor
public class PaymentService {

	static final String PAYMENT_NOT_FOUND = "PAYMENT_NOT_FOUND";
	static final String PAYMENT_NOT_ALLOWED = "PAYMENT_NOT_ALLOWED";
	static final String PAYMENT_EXCEEDS_BALANCE = "PAYMENT_EXCEEDS_BALANCE";
	static final String PAYMENT_ALREADY_VOIDED = "PAYMENT_ALREADY_VOIDED";
	static final String PAYMENT_DATE_IN_FUTURE = "PAYMENT_DATE_IN_FUTURE";
	static final String INVALID_PAYMENT_TYPE = "INVALID_PAYMENT_TYPE";
	static final String IDEMPOTENCY_KEY_REUSED = "IDEMPOTENCY_KEY_REUSED";

	private static final int MAX_IDEMPOTENCY_KEY_LENGTH = 100;

	private final PaymentRepository paymentRepository;
	private final OrderService orderService;
	private final UserService userService;
	private final Clock clock;

	@Transactional(readOnly = true)
	public OrderPaymentsResponse getForOrder(Long orderId, CurrentUser user) {
		return toResponse(orderService.getPayable(orderId, user));
	}

	/**
	 * Ghi phiếu thu hoặc hoàn. Cùng người gửi lại cùng {@code idempotencyKey} thì không tạo phiếu mới.
	 * Dòng đơn bị khóa tới hết transaction nên hai phiếu cùng lúc không cùng vượt số còn lại.
	 */
	@Transactional
	public OrderPaymentsResponse recordForOrder(Long orderId, PaymentRequest request, String idempotencyKey,
			CurrentUser user) {
		PayableOrder order = orderService.lockPayable(orderId, user);
		String key = normalizeKey(idempotencyKey);
		Optional<Payment> previous = key == null ? Optional.empty()
				: paymentRepository.findByCreatedByAndIdempotencyKey(user.id(), key);
		if (previous.isPresent()) {
			if (previous.get().getSourceType() != PaymentSourceType.ORDER
					|| !previous.get().getSourceId().equals(orderId)) {
				throw new BusinessException(HttpStatus.CONFLICT, IDEMPOTENCY_KEY_REUSED,
						"Idempotency-Key này đã dùng cho một phiếu khác.");
			}
			return toResponse(order);
		}

		BigDecimal paid = netPaid(paymentsOf(orderId));
		switch (request.type()) {
			case RECEIPT -> checkReceipt(order, paid, request.amount());
			case REFUND -> checkRefund(paid, request.amount());
			case VOID -> throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, INVALID_PAYMENT_TYPE,
					"Muốn hủy phiếu ghi sai thì dùng chức năng hủy phiếu.");
		}

		Instant now = clock.instant();
		Instant paidAt = request.paidAt() == null ? now : request.paidAt();
		if (paidAt.isAfter(now)) {
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, PAYMENT_DATE_IN_FUTURE,
					"Ngày thu tiền không được ở tương lai.");
		}
		save(Payment.entry(PaymentSourceType.ORDER, orderId, request.type(), request.method(), request.amount(),
				paidAt, request.reference(), request.note(), key, user.id()));
		return toResponse(order);
	}

	// Đảo một phiếu ghi sai. Không cho đảo nếu số đã thu sau đó ra ngoài khoảng 0 đến tổng tiền đơn
	@Transactional
	public OrderPaymentsResponse voidForOrder(Long orderId, Long paymentId, String reason, CurrentUser user) {
		PayableOrder order = orderService.lockPayable(orderId, user);
		List<Payment> payments = paymentsOf(orderId);
		Payment target = payments.stream()
				.filter(p -> p.getId().equals(paymentId) && p.getType() != PaymentType.VOID)
				.findFirst()
				.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, PAYMENT_NOT_FOUND,
						"Không tìm thấy phiếu thu."));
		if (payments.stream().anyMatch(p -> paymentId.equals(p.getReversalOfId()))) {
			throw alreadyVoided();
		}

		BigDecimal after = netPaid(payments).subtract(target.effect());
		if (after.signum() < 0) {
			throw exceeds("Phiếu thu này đã được hoàn tiền một phần; hủy phiếu hoàn trước.");
		}
		if (after.compareTo(order.total()) > 0) {
			throw exceeds("Hủy phiếu hoàn này thì số đã thu vượt tổng tiền đơn " + vnd(order.total()) + ".");
		}
		save(Payment.voidOf(target, reason, clock.instant(), user.id()));
		return toResponse(order);
	}

	// ----- Nội bộ -----

	private static void checkReceipt(PayableOrder order, BigDecimal paid, BigDecimal amount) {
		if (order.status() != OrderStatus.CONFIRMED && order.status() != OrderStatus.DELIVERED) {
			throw new BusinessException(HttpStatus.CONFLICT, PAYMENT_NOT_ALLOWED,
					"Chỉ thu tiền cho đơn đã xác nhận hoặc đã giao.");
		}
		BigDecimal remaining = order.total().subtract(paid);
		if (amount.compareTo(remaining) > 0) {
			throw exceeds("Số tiền còn phải thu là " + vnd(remaining) + ".");
		}
	}

	private static void checkRefund(BigDecimal paid, BigDecimal amount) {
		if (amount.compareTo(paid) > 0) {
			throw exceeds("Chỉ hoàn được tối đa số đã thu là " + vnd(paid) + ".");
		}
	}

	// Unique index là chốt cuối khi khóa đơn bị bỏ qua (ví dụ hai request đảo cùng một phiếu)
	private void save(Payment payment) {
		try {
			paymentRepository.saveAndFlush(payment);
		} catch (DataIntegrityViolationException e) {
			if (payment.getType() == PaymentType.VOID) {
				throw alreadyVoided();
			}
			throw new BusinessException(HttpStatus.CONFLICT, IDEMPOTENCY_KEY_REUSED,
					"Phiếu này đang được lưu. Tải lại trang để xem kết quả.");
		}
	}

	private List<Payment> paymentsOf(Long orderId) {
		return paymentRepository.findBySourceTypeAndSourceIdOrderByIdAsc(PaymentSourceType.ORDER, orderId);
	}

	private static BigDecimal netPaid(List<Payment> payments) {
		Map<Long, Payment> voids = voidsByOriginal(payments);
		return payments.stream()
				.filter(p -> !voids.containsKey(p.getId()))
				.map(Payment::effect)
				.reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	private static Map<Long, Payment> voidsByOriginal(List<Payment> payments) {
		return payments.stream()
				.filter(p -> p.getType() == PaymentType.VOID)
				.collect(Collectors.toMap(Payment::getReversalOfId, Function.identity()));
	}

	private OrderPaymentsResponse toResponse(PayableOrder order) {
		List<Payment> payments = paymentsOf(order.id());
		Map<Long, Payment> voids = voidsByOriginal(payments);
		Map<Long, String> names = userService.getFullNames(
				payments.stream().map(Payment::getCreatedBy).filter(Objects::nonNull).distinct().toList());

		BigDecimal paid = netPaid(payments);
		boolean cancelled = order.status() == OrderStatus.CANCELLED;
		BigDecimal remaining = cancelled ? BigDecimal.ZERO : order.total().subtract(paid).max(BigDecimal.ZERO);
		List<PaymentResponse> entries = payments.stream()
				.filter(p -> p.getType() != PaymentType.VOID)
				.map(p -> {
					Payment voided = voids.get(p.getId());
					return new PaymentResponse(p.getId(), p.getType(), p.getMethod(), p.getAmount(), p.getPaidAt(),
							p.getReference(), p.getNote(), p.getCreatedBy(), names.get(p.getCreatedBy()),
							p.getCreatedAt(), voided != null,
							voided == null ? null : voided.getNote(),
							voided == null ? null : voided.getCreatedAt(),
							voided == null ? null : names.get(voided.getCreatedBy()));
				})
				.toList();
		return new OrderPaymentsResponse(order.id(), order.code(), order.status(), order.total(), paid, remaining,
				statusOf(cancelled, order.total(), paid), entries);
	}

	private static PaymentStatus statusOf(boolean cancelled, BigDecimal total, BigDecimal paid) {
		if (cancelled) {
			return paid.signum() > 0 ? PaymentStatus.REFUND_DUE : PaymentStatus.UNPAID;
		}
		if (paid.compareTo(total) >= 0) {
			return PaymentStatus.PAID;
		}
		return paid.signum() == 0 ? PaymentStatus.UNPAID : PaymentStatus.PARTIALLY_PAID;
	}

	private static String normalizeKey(String key) {
		if (key == null || key.isBlank()) {
			return null;
		}
		String trimmed = key.trim();
		if (trimmed.length() > MAX_IDEMPOTENCY_KEY_LENGTH) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_IDEMPOTENCY_KEY",
					"Idempotency-Key tối đa " + MAX_IDEMPOTENCY_KEY_LENGTH + " ký tự.");
		}
		return trimmed;
	}

	// 17500000 → "17.500.000 đ"
	private static String vnd(BigDecimal amount) {
		DecimalFormatSymbols symbols = new DecimalFormatSymbols();
		symbols.setGroupingSeparator('.');
		return new DecimalFormat("#,##0", symbols).format(amount) + " đ";
	}

	private static BusinessException exceeds(String message) {
		return new BusinessException(HttpStatus.CONFLICT, PAYMENT_EXCEEDS_BALANCE, message);
	}

	private static BusinessException alreadyVoided() {
		return new BusinessException(HttpStatus.CONFLICT, PAYMENT_ALREADY_VOIDED, "Phiếu này đã bị hủy trước đó.");
	}

}
