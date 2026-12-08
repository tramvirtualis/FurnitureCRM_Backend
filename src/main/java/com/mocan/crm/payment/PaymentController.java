package com.mocan.crm.payment;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mocan.crm.auth.CurrentUser;
import com.mocan.crm.payment.dto.OrderPaymentsResponse;
import com.mocan.crm.payment.dto.PaymentRequest;
import com.mocan.crm.payment.dto.VoidPaymentRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/orders/{orderId}/payments")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SALE')")
@Tag(name = "Payments", description = "Thu tiền, hoàn tiền cho đơn hàng (ADMIN, MANAGER, SALE trong phạm vi đơn; chỉ ADMIN, MANAGER hủy phiếu)")
class PaymentController {

	private final PaymentService paymentService;

	@GetMapping
	@Operation(summary = "Tình hình thu tiền của đơn kèm các phiếu",
			description = "Đã thu, còn lại và trạng thái (UNPAID, PARTIALLY_PAID, PAID, REFUND_DUE) do backend tính.")
	@ApiResponse(responseCode = "200", description = "Tình hình thu tiền")
	@ApiResponse(responseCode = "404", description = "Đơn không có hoặc ngoài phạm vi (code ORDER_NOT_FOUND)")
	OrderPaymentsResponse list(@PathVariable Long orderId, @AuthenticationPrincipal Jwt jwt) {
		return paymentService.getForOrder(orderId, CurrentUser.from(jwt));
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Ghi phiếu thu hoặc phiếu hoàn tiền",
			description = "Thu được khi đơn đã xác nhận hoặc đã giao, tối đa số còn lại. Hoàn được tối đa số đã thu. "
					+ "Gửi lại cùng Idempotency-Key thì không tạo phiếu mới.")
	@ApiResponse(responseCode = "201", description = "Đã ghi; trả về tình hình thu tiền mới")
	@ApiResponse(responseCode = "409", description = "Đơn chưa thu được, vượt số còn lại / số đã thu (code PAYMENT_NOT_ALLOWED, PAYMENT_EXCEEDS_BALANCE)")
	@ApiResponse(responseCode = "422", description = "Ngày thu ở tương lai hoặc type VOID (code PAYMENT_DATE_IN_FUTURE, INVALID_PAYMENT_TYPE)")
	OrderPaymentsResponse record(@PathVariable Long orderId, @Valid @RequestBody PaymentRequest request,
			@Parameter(description = "Khóa ngẫu nhiên cho mỗi lần bấm lưu, tối đa 100 ký tự")
			@RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
			@AuthenticationPrincipal Jwt jwt) {
		return paymentService.recordForOrder(orderId, request, idempotencyKey, CurrentUser.from(jwt));
	}

	@PostMapping("/{paymentId}/void")
	@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
	@Operation(summary = "Hủy phiếu ghi sai",
			description = "Phiếu gốc vẫn được giữ, kèm phiếu đảo ghi lý do; không còn tính vào số đã thu.")
	@ApiResponse(responseCode = "200", description = "Đã hủy; trả về tình hình thu tiền mới")
	@ApiResponse(responseCode = "404", description = "Không có phiếu này trong đơn (code PAYMENT_NOT_FOUND)")
	@ApiResponse(responseCode = "409", description = "Đã hủy trước đó, hoặc số đã thu sau khi hủy ra ngoài khoảng hợp lệ (code PAYMENT_ALREADY_VOIDED, PAYMENT_EXCEEDS_BALANCE)")
	OrderPaymentsResponse voidPayment(@PathVariable Long orderId, @PathVariable Long paymentId,
			@Valid @RequestBody VoidPaymentRequest request, @AuthenticationPrincipal Jwt jwt) {
		return paymentService.voidForOrder(orderId, paymentId, request.reason(), CurrentUser.from(jwt));
	}

}
