package com.mocan.crm.store;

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
import com.mocan.crm.store.dto.StoreRequest;
import com.mocan.crm.store.dto.StoreResponse;
import com.mocan.crm.store.dto.StoreSearchRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/stores")
@RequiredArgsConstructor
@Tag(name = "Stores", description = "Chi nhánh (mọi vai trò xem được, ADMIN quản lý)")
class StoreController {

	private final StoreService storeService;

	@GetMapping
	@Operation(summary = "Danh sách chi nhánh", description = "Sắp xếp theo tên.")
	@ApiResponse(responseCode = "200", description = "Một trang chi nhánh")
	PageResponse<StoreResponse> search(@Valid @ParameterObject @ModelAttribute StoreSearchRequest search) {
		return storeService.search(search);
	}

	@GetMapping("/{id}")
	@Operation(summary = "Chi tiết chi nhánh")
	@ApiResponse(responseCode = "200", description = "Chi nhánh")
	@ApiResponse(responseCode = "404", description = "Không có chi nhánh này (code STORE_NOT_FOUND)")
	StoreResponse get(@PathVariable Long id) {
		return storeService.get(id);
	}

	@PostMapping
	@PreAuthorize("hasRole('ADMIN')")
	@Operation(summary = "Thêm chi nhánh")
	@ApiResponse(responseCode = "201", description = "Đã tạo")
	@ApiResponse(responseCode = "409", description = "Trùng mã chi nhánh (code STORE_CODE_EXISTS)")
	ResponseEntity<StoreResponse> create(@Valid @RequestBody StoreRequest request) {
		StoreResponse created = storeService.create(request);
		return ResponseEntity.created(URI.create("/api/v1/stores/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	@Operation(summary = "Sửa thông tin chi nhánh")
	@ApiResponse(responseCode = "200", description = "Đã cập nhật")
	@ApiResponse(responseCode = "409", description = "Trùng mã chi nhánh (code STORE_CODE_EXISTS)")
	StoreResponse update(@PathVariable Long id, @Valid @RequestBody StoreRequest request) {
		return storeService.update(id, request);
	}

	@PostMapping("/{id}/deactivate")
	@PreAuthorize("hasRole('ADMIN')")
	@Operation(summary = "Ngừng hoạt động chi nhánh",
			description = "Kho, nhóm, đơn, dự án đang gắn giữ nguyên; chỉ không gắn mới được nữa.")
	@ApiResponse(responseCode = "200", description = "Đã ngừng hoạt động")
	StoreResponse deactivate(@PathVariable Long id) {
		return storeService.setActive(id, false);
	}

	@PostMapping("/{id}/activate")
	@PreAuthorize("hasRole('ADMIN')")
	@Operation(summary = "Mở lại chi nhánh đã ngừng")
	@ApiResponse(responseCode = "200", description = "Đã mở lại")
	StoreResponse activate(@PathVariable Long id) {
		return storeService.setActive(id, true);
	}

}
