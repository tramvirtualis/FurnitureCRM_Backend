package com.mocan.crm.inventory;

import java.net.URI;
import java.util.List;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mocan.crm.auth.CurrentUser;
import com.mocan.crm.common.web.PageResponse;
import com.mocan.crm.inventory.dto.InventoryResponse;
import com.mocan.crm.inventory.dto.InventorySearchRequest;
import com.mocan.crm.inventory.dto.ReverseMovementRequest;
import com.mocan.crm.inventory.dto.StockAdjustmentRequest;
import com.mocan.crm.inventory.dto.StockMovementRequest;
import com.mocan.crm.inventory.dto.StockMovementResponse;
import com.mocan.crm.inventory.dto.StockMovementSearchRequest;
import com.mocan.crm.inventory.dto.StockTransferRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.groups.Default;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Inventory", description = "Tồn kho và thẻ kho (mọi vai trò xem tồn; ADMIN, MANAGER ghi phiếu kho)")
class InventoryController {

	private static final String CAN_MANAGE = "hasAnyRole('ADMIN', 'MANAGER')";
	private static final String MOVEMENTS = "/api/v1/stock-movements/";

	private final InventoryService inventoryService;

	@GetMapping("/inventories")
	@Operation(summary = "Tồn kho theo kho và biến thể, có lọc và phân trang",
			description = "Lọc theo kho, theo một biến thể (xem ở mọi kho) hoặc tìm theo tên sản phẩm, SKU.")
	@ApiResponse(responseCode = "200", description = "Một trang dòng tồn")
	PageResponse<InventoryResponse> search(@Valid @ParameterObject @ModelAttribute InventorySearchRequest search) {
		return inventoryService.search(search);
	}

	@GetMapping("/stock-movements")
	@PreAuthorize(CAN_MANAGE)
	@Operation(summary = "Thẻ kho", description = "Mới nhất trước. Lọc theo kho và / hoặc biến thể.")
	@ApiResponse(responseCode = "200", description = "Một trang phiếu kho")
	PageResponse<StockMovementResponse> searchMovements(
			@Valid @ParameterObject @ModelAttribute StockMovementSearchRequest search) {
		return inventoryService.searchMovements(search);
	}

	@GetMapping("/stock-movements/{id}")
	@PreAuthorize(CAN_MANAGE)
	@Operation(summary = "Chi tiết một phiếu kho")
	@ApiResponse(responseCode = "404", description = "Không có phiếu này (code MOVEMENT_NOT_FOUND)")
	StockMovementResponse getMovement(@PathVariable Long id) {
		return inventoryService.getMovement(id);
	}

	@PostMapping("/stock-movements/receipts")
	@PreAuthorize(CAN_MANAGE)
	@Operation(summary = "Nhập kho")
	@ApiResponse(responseCode = "201", description = "Đã ghi phiếu nhập")
	@ApiResponse(responseCode = "422", description = "Kho ngừng dùng (WAREHOUSE_INACTIVE), kho hoặc biến thể không hợp lệ (INVALID_WAREHOUSE, INVALID_VARIANT)")
	ResponseEntity<StockMovementResponse> receive(@Valid @RequestBody StockMovementRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		return created(inventoryService.receive(request, CurrentUser.from(jwt)));
	}

	@PostMapping("/stock-movements/issues")
	@PreAuthorize(CAN_MANAGE)
	@Operation(summary = "Xuất kho thủ công", description = "Hư hỏng, trả nhà cung cấp, xuất mẫu... Phải ghi lý do.")
	@ApiResponse(responseCode = "201", description = "Đã ghi phiếu xuất")
	@ApiResponse(responseCode = "409", description = "Không đủ hàng có thể bán (code INVENTORY_INSUFFICIENT)")
	ResponseEntity<StockMovementResponse> issue(
			@Validated({ Default.class, StockMovementRequest.Issue.class }) @RequestBody StockMovementRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		return created(inventoryService.issue(request, CurrentUser.from(jwt)));
	}

	@PostMapping("/stock-movements/adjustments")
	@PreAuthorize(CAN_MANAGE)
	@Operation(summary = "Kiểm kê", description = "Đặt số đang có về số đếm được; thẻ kho ghi phần chênh lệch.")
	@ApiResponse(responseCode = "201", description = "Đã ghi phiếu kiểm kê")
	@ApiResponse(responseCode = "409", description = "Số đếm thấp hơn số đang giữ cho đơn (code INVALID_ADJUSTMENT)")
	@ApiResponse(responseCode = "422", description = "Số đếm bằng số trên hệ thống (code INVENTORY_NO_CHANGE)")
	ResponseEntity<StockMovementResponse> adjust(@Valid @RequestBody StockAdjustmentRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		return created(inventoryService.adjust(request, CurrentUser.from(jwt)));
	}

	@PostMapping("/stock-movements/transfers")
	@PreAuthorize(CAN_MANAGE)
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Chuyển kho", description = "Trả về hai phiếu: xuất ở kho đi, nhập ở kho đến.")
	@ApiResponse(responseCode = "201", description = "Đã ghi hai phiếu chuyển kho")
	@ApiResponse(responseCode = "409", description = "Kho đi không đủ hàng (code INVENTORY_INSUFFICIENT)")
	@ApiResponse(responseCode = "422", description = "Kho đi trùng kho đến (code SAME_WAREHOUSE)")
	List<StockMovementResponse> transfer(@Valid @RequestBody StockTransferRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		return inventoryService.transfer(request, CurrentUser.from(jwt));
	}

	@PostMapping("/stock-movements/{id}/reverse")
	@PreAuthorize(CAN_MANAGE)
	@Operation(summary = "Đảo phiếu ghi nhầm", description = "Ghi một phiếu ngược dấu. Mỗi phiếu chỉ đảo được một lần.")
	@ApiResponse(responseCode = "201", description = "Đã ghi phiếu đảo")
	@ApiResponse(responseCode = "409", description = "Đã đảo rồi (MOVEMENT_ALREADY_REVERSED), loại phiếu không đảo được (MOVEMENT_NOT_REVERSIBLE) hoặc không đủ hàng để đảo (INVENTORY_INSUFFICIENT)")
	ResponseEntity<StockMovementResponse> reverse(@PathVariable Long id,
			@Valid @RequestBody(required = false) ReverseMovementRequest request, @AuthenticationPrincipal Jwt jwt) {
		return created(inventoryService.reverse(id, request, CurrentUser.from(jwt)));
	}

	private static ResponseEntity<StockMovementResponse> created(StockMovementResponse movement) {
		return ResponseEntity.created(URI.create(MOVEMENTS + movement.id())).body(movement);
	}

}
