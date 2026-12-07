package com.mocan.crm.inventory;

import java.net.URI;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mocan.crm.common.web.PageResponse;
import com.mocan.crm.inventory.dto.WarehouseRequest;
import com.mocan.crm.inventory.dto.WarehouseResponse;
import com.mocan.crm.inventory.dto.WarehouseSearchRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/warehouses")
@RequiredArgsConstructor
@Tag(name = "Warehouses", description = "Kho, showroom giữ hàng (mọi vai trò xem được, ADMIN quản lý)")
class WarehouseController {

	private final WarehouseService warehouseService;

	@GetMapping
	@Operation(summary = "Danh sách kho", description = "Sắp xếp theo mã kho.")
	@ApiResponse(responseCode = "200", description = "Một trang kho")
	PageResponse<WarehouseResponse> search(@Valid @ParameterObject @ModelAttribute WarehouseSearchRequest search) {
		return warehouseService.search(search);
	}

	@PostMapping
	@PreAuthorize("hasRole('ADMIN')")
	@Operation(summary = "Thêm kho")
	@ApiResponse(responseCode = "201", description = "Đã tạo")
	@ApiResponse(responseCode = "409", description = "Trùng mã kho (code WAREHOUSE_CODE_EXISTS)")
	ResponseEntity<WarehouseResponse> create(@Valid @RequestBody WarehouseRequest request) {
		WarehouseResponse created = warehouseService.create(request);
		return ResponseEntity.created(URI.create("/api/v1/warehouses/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	@Operation(summary = "Sửa mã, tên, địa chỉ kho")
	@ApiResponse(responseCode = "200", description = "Đã cập nhật")
	@ApiResponse(responseCode = "409", description = "Trùng mã kho (code WAREHOUSE_CODE_EXISTS)")
	WarehouseResponse update(@PathVariable Long id, @Valid @RequestBody WarehouseRequest request) {
		return warehouseService.update(id, request);
	}

	@PostMapping("/{id}/deactivate")
	@PreAuthorize("hasRole('ADMIN')")
	@Operation(summary = "Ngừng dùng kho", description = "Chỉ ngừng được kho đã hết hàng.")
	@ApiResponse(responseCode = "200", description = "Đã ngừng dùng")
	@ApiResponse(responseCode = "409", description = "Kho còn hàng (code WAREHOUSE_NOT_EMPTY)")
	WarehouseResponse deactivate(@PathVariable Long id) {
		return warehouseService.deactivate(id);
	}

	@PostMapping("/{id}/activate")
	@PreAuthorize("hasRole('ADMIN')")
	@Operation(summary = "Dùng lại kho đã ngừng")
	@ApiResponse(responseCode = "200", description = "Đã dùng lại")
	WarehouseResponse activate(@PathVariable Long id) {
		return warehouseService.activate(id);
	}

}
