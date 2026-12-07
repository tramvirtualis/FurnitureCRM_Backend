package com.mocan.crm.product;

import java.net.URI;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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

import com.mocan.crm.common.web.PageResponse;
import com.mocan.crm.product.dto.CreateProductRequest;
import com.mocan.crm.product.dto.ProductResponse;
import com.mocan.crm.product.dto.ProductSearchRequest;
import com.mocan.crm.product.dto.ProductSummaryResponse;
import com.mocan.crm.product.dto.ProductVariantRequest;
import com.mocan.crm.product.dto.ProductVariantResponse;
import com.mocan.crm.product.dto.UpdateProductRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
@Tag(name = "Products", description = "Danh mục sản phẩm và biến thể (mọi vai trò xem được, ADMIN và MANAGER được sửa)")
class ProductController {

	private static final String CAN_EDIT = "hasAnyRole('ADMIN', 'MANAGER')";

	private final ProductService productService;

	@GetMapping
	@Operation(summary = "Danh mục sản phẩm, có lọc và phân trang",
			description = "Sắp xếp theo tên. Mỗi dòng có số biến thể và khoảng giá, không kèm chi tiết biến thể.")
	@ApiResponse(responseCode = "200", description = "Một trang sản phẩm")
	@ApiResponse(responseCode = "400", description = "Tham số sai, ví dụ size > 100 (code VALIDATION_FAILED)")
	PageResponse<ProductSummaryResponse> search(@Valid @ParameterObject @ModelAttribute ProductSearchRequest search) {
		return productService.search(search);
	}

	@GetMapping("/{id}")
	@Operation(summary = "Chi tiết sản phẩm kèm các biến thể")
	@ApiResponse(responseCode = "200", description = "Thông tin sản phẩm")
	@ApiResponse(responseCode = "404", description = "Không có hoặc đã xóa (code PRODUCT_NOT_FOUND)")
	ProductResponse get(@PathVariable Long id) {
		return productService.get(id);
	}

	@PostMapping
	@PreAuthorize(CAN_EDIT)
	@Operation(summary = "Thêm sản phẩm kèm biến thể", description = "Cần ít nhất một biến thể.")
	@ApiResponse(responseCode = "201", description = "Đã tạo, header Location trỏ tới sản phẩm mới")
	@ApiResponse(responseCode = "409", description = "Trùng SKU hoặc hai biến thể trùng bộ giá trị (code PRODUCT_SKU_EXISTS, PRODUCT_VARIANT_OPTIONS_EXIST)")
	@ApiResponse(responseCode = "422", description = "Giá trị thuộc tính sai hoặc thiếu, hoặc thiếu tên khi không chọn thuộc tính (code PRODUCT_VARIANT_OPTIONS_INVALID, PRODUCT_VARIANT_NAME_REQUIRED)")
	ResponseEntity<ProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
		ProductResponse created = productService.create(request);
		return ResponseEntity.created(URI.create("/api/v1/products/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	@PreAuthorize(CAN_EDIT)
	@Operation(summary = "Sửa tên, loại, mô tả, thông số sản phẩm")
	@ApiResponse(responseCode = "200", description = "Đã cập nhật")
	@ApiResponse(responseCode = "404", description = "Không có hoặc đã xóa (code PRODUCT_NOT_FOUND)")
	@ApiResponse(responseCode = "409", description = "Đổi loại mà biến thể không khớp bộ thuộc tính của loại mới (code PRODUCT_CATEGORY_ATTRIBUTES_MISMATCH)")
	ProductResponse update(@PathVariable Long id, @Valid @RequestBody UpdateProductRequest request) {
		return productService.update(id, request);
	}

	@DeleteMapping("/{id}")
	@PreAuthorize(CAN_EDIT)
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Xóa sản phẩm (xóa mềm cả các biến thể)", description = "SKU của các biến thể được dùng lại sau khi xóa.")
	@ApiResponse(responseCode = "204", description = "Đã xóa")
	void delete(@PathVariable Long id) {
		productService.delete(id);
	}

	@GetMapping("/{id}/variants/{variantId}")
	@Operation(summary = "Chi tiết một biến thể")
	@ApiResponse(responseCode = "404", description = "Không có biến thể này trong sản phẩm (code PRODUCT_VARIANT_NOT_FOUND)")
	ProductVariantResponse getVariant(@PathVariable Long id, @PathVariable Long variantId) {
		return productService.getVariant(id, variantId);
	}

	@PostMapping("/{id}/variants")
	@PreAuthorize(CAN_EDIT)
	@Operation(summary = "Thêm biến thể cho sản phẩm")
	@ApiResponse(responseCode = "201", description = "Đã tạo, header Location trỏ tới biến thể mới")
	@ApiResponse(responseCode = "409", description = "Trùng SKU hoặc trùng bộ giá trị với biến thể khác (code PRODUCT_SKU_EXISTS, PRODUCT_VARIANT_OPTIONS_EXIST)")
	@ApiResponse(responseCode = "422", description = "Giá trị thuộc tính sai hoặc thiếu (code PRODUCT_VARIANT_OPTIONS_INVALID, PRODUCT_VARIANT_NAME_REQUIRED)")
	ResponseEntity<ProductVariantResponse> addVariant(@PathVariable Long id,
			@Valid @RequestBody ProductVariantRequest request) {
		ProductVariantResponse created = productService.addVariant(id, request);
		return ResponseEntity.created(URI.create("/api/v1/products/" + id + "/variants/" + created.id()))
				.body(created);
	}

	@PutMapping("/{id}/variants/{variantId}")
	@PreAuthorize(CAN_EDIT)
	@Operation(summary = "Sửa SKU, giá và giá trị thuộc tính của biến thể", description = "Giá trị đã ngừng dùng vẫn giữ được nếu biến thể đang có sẵn.")
	@ApiResponse(responseCode = "200", description = "Đã cập nhật")
	@ApiResponse(responseCode = "409", description = "Trùng SKU hoặc trùng bộ giá trị (code PRODUCT_SKU_EXISTS, PRODUCT_VARIANT_OPTIONS_EXIST)")
	@ApiResponse(responseCode = "422", description = "Giá trị thuộc tính sai hoặc thiếu (code PRODUCT_VARIANT_OPTIONS_INVALID, PRODUCT_VARIANT_NAME_REQUIRED)")
	ProductVariantResponse updateVariant(@PathVariable Long id, @PathVariable Long variantId,
			@Valid @RequestBody ProductVariantRequest request) {
		return productService.updateVariant(id, variantId, request);
	}

	@DeleteMapping("/{id}/variants/{variantId}")
	@PreAuthorize(CAN_EDIT)
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Xóa biến thể (xóa mềm)")
	@ApiResponse(responseCode = "204", description = "Đã xóa")
	@ApiResponse(responseCode = "409", description = "Biến thể cuối cùng của sản phẩm (code PRODUCT_LAST_VARIANT)")
	void deleteVariant(@PathVariable Long id, @PathVariable Long variantId) {
		productService.deleteVariant(id, variantId);
	}

}
