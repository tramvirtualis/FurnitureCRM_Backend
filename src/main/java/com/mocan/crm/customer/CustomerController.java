package com.mocan.crm.customer;

import java.net.URI;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mocan.crm.auth.CurrentUser;
import com.mocan.crm.common.web.PageResponse;
import com.mocan.crm.customer.dto.CustomerRequest;
import com.mocan.crm.customer.dto.CustomerResponse;
import com.mocan.crm.customer.dto.CustomerSearchRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/customers")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SALE')")
@Tag(name = "Customers", description = "Khách hàng (ADMIN thấy tất cả, MANAGER thấy khách của nhóm, SALE thấy khách của mình)")
class CustomerController {

	private final CustomerService customerService;

	@GetMapping
	@Operation(summary = "Danh sách khách, có lọc và phân trang", description = "Sắp xếp mới nhất trước.")
	@ApiResponse(responseCode = "200", description = "Một trang khách hàng")
	@ApiResponse(responseCode = "400", description = "Tham số sai, ví dụ size > 100 (code VALIDATION_FAILED)")
	PageResponse<CustomerResponse> search(@Valid @ParameterObject @ModelAttribute CustomerSearchRequest search,
			@AuthenticationPrincipal Jwt jwt) {
		return customerService.search(search, CurrentUser.from(jwt));
	}

	@GetMapping("/{id}")
	@Operation(summary = "Chi tiết một khách")
	@ApiResponse(responseCode = "200", description = "Thông tin khách")
	@ApiResponse(responseCode = "404", description = "Không có hoặc ngoài phạm vi được xem (code CUSTOMER_NOT_FOUND)")
	CustomerResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
		return customerService.get(id, CurrentUser.from(jwt));
	}

	@PostMapping
	@Operation(summary = "Thêm khách", description = "SALE thêm thì tự là người phụ trách.")
	@ApiResponse(responseCode = "201", description = "Đã tạo, header Location trỏ tới khách mới")
	@ApiResponse(responseCode = "409", description = "Trùng số điện thoại (code CUSTOMER_PHONE_EXISTS)")
	@ApiResponse(responseCode = "422", description = "Người phụ trách không hợp lệ (code INVALID_OWNER)")
	ResponseEntity<CustomerResponse> create(@Valid @RequestBody CustomerRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		CustomerResponse created = customerService.create(request, CurrentUser.from(jwt));
		return ResponseEntity.created(URI.create("/api/v1/customers/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	@Operation(summary = "Cập nhật khách", description = "Chỉ ADMIN, MANAGER được đổi người phụ trách.")
	@ApiResponse(responseCode = "200", description = "Đã cập nhật")
	@ApiResponse(responseCode = "403", description = "SALE đổi người phụ trách (code OWNER_CHANGE_NOT_ALLOWED)")
	@ApiResponse(responseCode = "409", description = "Trùng số điện thoại (code CUSTOMER_PHONE_EXISTS)")
	CustomerResponse update(@PathVariable Long id, @Valid @RequestBody CustomerRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		return customerService.update(id, request, CurrentUser.from(jwt));
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
	@Operation(summary = "Xóa khách (xóa mềm)", description = "Chỉ ADMIN, MANAGER. Số điện thoại được dùng lại sau khi xóa.")
	@ApiResponse(responseCode = "204", description = "Đã xóa")
	void delete(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
		customerService.delete(id, CurrentUser.from(jwt));
	}

}
