package com.mocan.crm.product;

import java.net.URI;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mocan.crm.product.dto.AttributeValueRequest;
import com.mocan.crm.product.dto.AttributeValueResponse;
import com.mocan.crm.product.dto.ProductAttributeRequest;
import com.mocan.crm.product.dto.ProductAttributeResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/product-attributes")
@RequiredArgsConstructor
@Tag(name = "Product attributes",
		description = "Danh mục thuộc tính dùng chung (Màu, Kích thước...) và giá trị (mọi vai trò xem được, ADMIN và MANAGER được sửa)")
class ProductAttributeController {

	private static final String CAN_EDIT = "hasAnyRole('ADMIN', 'MANAGER')";

	private final ProductAttributeService attributeService;

	@GetMapping
	@Operation(summary = "Mọi thuộc tính kèm giá trị", description = "Sắp theo tên; giá trị theo thứ tự hiện trong ô chọn, kể cả giá trị đã ngừng dùng.")
	List<ProductAttributeResponse> list() {
		return attributeService.list();
	}

	@GetMapping("/{id}")
	@Operation(summary = "Chi tiết thuộc tính")
	@ApiResponse(responseCode = "404", description = "Không có (code PRODUCT_ATTRIBUTE_NOT_FOUND)")
	ProductAttributeResponse get(@PathVariable Long id) {
		return attributeService.get(id);
	}

	@PostMapping
	@PreAuthorize(CAN_EDIT)
	@Operation(summary = "Thêm thuộc tính, có thể kèm giá trị ban đầu")
	@ApiResponse(responseCode = "201", description = "Đã tạo, header Location trỏ tới thuộc tính mới")
	@ApiResponse(responseCode = "409", description = "Trùng tên thuộc tính hoặc trùng giá trị (code PRODUCT_ATTRIBUTE_EXISTS, PRODUCT_ATTRIBUTE_VALUE_EXISTS)")
	ResponseEntity<ProductAttributeResponse> create(@Valid @RequestBody ProductAttributeRequest request) {
		ProductAttributeResponse created = attributeService.create(request);
		return ResponseEntity.created(URI.create("/api/v1/product-attributes/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	@PreAuthorize(CAN_EDIT)
	@Operation(summary = "Đổi tên thuộc tính", description = "Bỏ qua values; giá trị sửa qua /values.")
	@ApiResponse(responseCode = "409", description = "Trùng tên (code PRODUCT_ATTRIBUTE_EXISTS)")
	ProductAttributeResponse rename(@PathVariable Long id, @Valid @RequestBody ProductAttributeRequest request) {
		return attributeService.rename(id, request);
	}

	@DeleteMapping("/{id}")
	@PreAuthorize(CAN_EDIT)
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Xóa thuộc tính cùng các giá trị")
	@ApiResponse(responseCode = "204", description = "Đã xóa")
	@ApiResponse(responseCode = "409", description = "Đang nằm trong bộ thuộc tính của loại sản phẩm hoặc đã có biến thể dùng (code PRODUCT_ATTRIBUTE_IN_USE)")
	void delete(@PathVariable Long id) {
		attributeService.delete(id);
	}

	@PostMapping("/{id}/values")
	@PreAuthorize(CAN_EDIT)
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Thêm giá trị vào cuối danh sách")
	@ApiResponse(responseCode = "201", description = "Đã tạo")
	@ApiResponse(responseCode = "409", description = "Trùng giá trị, không phân biệt hoa thường (code PRODUCT_ATTRIBUTE_VALUE_EXISTS)")
	AttributeValueResponse addValue(@PathVariable Long id, @Valid @RequestBody AttributeValueRequest request) {
		return attributeService.addValue(id, request);
	}

	@PutMapping("/{id}/values/{valueId}")
	@PreAuthorize(CAN_EDIT)
	@Operation(summary = "Đổi tên hoặc ngừng dùng giá trị",
			description = "Đổi tên thì tên các biến thể đang dùng được ghép lại; đơn hàng cũ giữ tên lúc đặt.")
	@ApiResponse(responseCode = "404", description = "Không có giá trị này trong thuộc tính (code PRODUCT_ATTRIBUTE_VALUE_NOT_FOUND)")
	@ApiResponse(responseCode = "409", description = "Trùng giá trị (code PRODUCT_ATTRIBUTE_VALUE_EXISTS)")
	AttributeValueResponse updateValue(@PathVariable Long id, @PathVariable Long valueId,
			@Valid @RequestBody AttributeValueRequest request) {
		return attributeService.updateValue(id, valueId, request);
	}

	@DeleteMapping("/{id}/values/{valueId}")
	@PreAuthorize(CAN_EDIT)
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Xóa giá trị chưa có biến thể nào dùng")
	@ApiResponse(responseCode = "204", description = "Đã xóa")
	@ApiResponse(responseCode = "409", description = "Đã có biến thể dùng, hãy ngừng dùng thay vì xóa (code PRODUCT_ATTRIBUTE_VALUE_IN_USE)")
	void deleteValue(@PathVariable Long id, @PathVariable Long valueId) {
		attributeService.deleteValue(id, valueId);
	}

}
