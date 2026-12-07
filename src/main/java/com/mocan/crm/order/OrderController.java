package com.mocan.crm.order;

import java.net.URI;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mocan.crm.auth.CurrentUser;
import com.mocan.crm.common.web.PageResponse;
import com.mocan.crm.order.dto.CancelOrderRequest;
import com.mocan.crm.order.dto.OrderRequest;
import com.mocan.crm.order.dto.OrderResponse;
import com.mocan.crm.order.dto.OrderSearchRequest;
import com.mocan.crm.order.dto.OrderSummaryResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SALE')")
@Tag(name = "Orders", description = "Đơn bán lẻ (ADMIN thấy tất cả, MANAGER thấy đơn của nhóm, SALE thấy đơn của mình)")
class OrderController {

	private final OrderService orderService;

	@GetMapping
	@Operation(summary = "Danh sách đơn, có lọc và phân trang", description = "Mới nhất trước; không kèm các dòng hàng.")
	@ApiResponse(responseCode = "200", description = "Một trang đơn")
	PageResponse<OrderSummaryResponse> search(@Valid @ParameterObject @ModelAttribute OrderSearchRequest search,
			@AuthenticationPrincipal Jwt jwt) {
		return orderService.search(search, CurrentUser.from(jwt));
	}

	@GetMapping("/{id}")
	@Operation(summary = "Chi tiết đơn kèm các dòng hàng")
	@ApiResponse(responseCode = "404", description = "Không có hoặc ngoài phạm vi được xem (code ORDER_NOT_FOUND)")
	OrderResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
		return orderService.get(id, CurrentUser.from(jwt));
	}

	@PostMapping
	@Operation(summary = "Tạo đơn nháp", description = "Giá lấy từ biến thể lúc lưu; tổng tiền do backend tính.")
	@ApiResponse(responseCode = "201", description = "Đã tạo, header Location trỏ tới đơn mới")
	@ApiResponse(responseCode = "422", description = "Khách, biến thể, kho hoặc giảm giá không hợp lệ (INVALID_CUSTOMER, INVALID_VARIANT, INVALID_WAREHOUSE, INVALID_DISCOUNT, DUPLICATE_ORDER_LINE)")
	ResponseEntity<OrderResponse> create(@Valid @RequestBody OrderRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		OrderResponse created = orderService.create(request, CurrentUser.from(jwt));
		return ResponseEntity.created(URI.create("/api/v1/orders/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	@Operation(summary = "Sửa đơn nháp", description = "Thay toàn bộ dòng hàng, chụp lại giá hiện tại.")
	@ApiResponse(responseCode = "200", description = "Đã cập nhật")
	@ApiResponse(responseCode = "409", description = "Đơn không còn là nháp (code ORDER_NOT_EDITABLE)")
	OrderResponse update(@PathVariable Long id, @Valid @RequestBody OrderRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		return orderService.update(id, request, CurrentUser.from(jwt));
	}

	@PostMapping("/{id}/confirm")
	@Operation(summary = "Xác nhận đơn và giữ hàng", description = "Thiếu hàng ở một dòng thì cả đơn không được xác nhận.")
	@ApiResponse(responseCode = "200", description = "Đã xác nhận")
	@ApiResponse(responseCode = "409", description = "Không đủ hàng (INVENTORY_INSUFFICIENT) hoặc đơn không còn là nháp (ORDER_INVALID_STATUS)")
	OrderResponse confirm(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
		return orderService.confirm(id, CurrentUser.from(jwt));
	}

	@PostMapping("/{id}/deliver")
	@Operation(summary = "Giao đơn và xuất kho", description = "Ghi phiếu SALE trên thẻ kho cho từng dòng.")
	@ApiResponse(responseCode = "200", description = "Đã giao")
	@ApiResponse(responseCode = "409", description = "Đơn chưa xác nhận hoặc đã giao, đã hủy (code ORDER_INVALID_STATUS)")
	OrderResponse deliver(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
		return orderService.deliver(id, CurrentUser.from(jwt));
	}

	@PostMapping("/{id}/cancel")
	@Operation(summary = "Hủy đơn chưa giao", description = "Đơn đã xác nhận thì trả lại hàng đang giữ.")
	@ApiResponse(responseCode = "200", description = "Đã hủy")
	@ApiResponse(responseCode = "409", description = "Đơn đã giao hoặc đã hủy (code ORDER_INVALID_STATUS)")
	OrderResponse cancel(@PathVariable Long id, @Valid @RequestBody CancelOrderRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		return orderService.cancel(id, request.reason(), CurrentUser.from(jwt));
	}

}
