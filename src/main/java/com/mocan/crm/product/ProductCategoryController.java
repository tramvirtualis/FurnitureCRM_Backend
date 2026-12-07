package com.mocan.crm.product;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mocan.crm.product.dto.CategoryAttributesRequest;
import com.mocan.crm.product.dto.CategoryAttributesResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/product-categories")
@RequiredArgsConstructor
@Tag(name = "Product categories", description = "Bộ thuộc tính của từng loại sản phẩm (mọi vai trò xem được, ADMIN và MANAGER được sửa)")
class ProductCategoryController {

	private final ProductAttributeService attributeService;

	@GetMapping
	@Operation(summary = "Bộ thuộc tính của mọi loại sản phẩm", description = "Đủ mọi loại, loại chưa có bộ thì danh sách rỗng.")
	List<CategoryAttributesResponse> list() {
		return attributeService.listCategories();
	}

	@GetMapping("/{category}")
	@Operation(summary = "Bộ thuộc tính của một loại, kèm giá trị để dựng form biến thể")
	CategoryAttributesResponse get(@PathVariable ProductCategory category) {
		return attributeService.getCategory(category);
	}

	@PutMapping("/{category}/attributes")
	@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
	@Operation(summary = "Thay cả bộ thuộc tính của một loại",
			description = "Thứ tự trong danh sách là thứ tự ghép tên biến thể; đổi thứ tự thì tên biến thể đang bán được ghép lại.")
	@ApiResponse(responseCode = "200", description = "Đã cập nhật")
	@ApiResponse(responseCode = "409", description = "Có biến thể đang bán không khớp bộ mới (code PRODUCT_CATEGORY_ATTRIBUTES_MISMATCH)")
	@ApiResponse(responseCode = "422", description = "Thuộc tính trùng hoặc không tồn tại (code PRODUCT_CATEGORY_ATTRIBUTES_INVALID)")
	CategoryAttributesResponse replace(@PathVariable ProductCategory category,
			@Valid @RequestBody CategoryAttributesRequest request) {
		return attributeService.replaceCategory(category, request);
	}

}
