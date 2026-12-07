package com.mocan.crm.product.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Thay cả bộ thuộc tính của một loại sản phẩm. Thứ tự trong danh sách là thứ tự ghép tên biến thể.
 * Danh sách rỗng: loại này gõ tên biến thể tự do.
 */
public record CategoryAttributesRequest(
		@NotNull @Size(max = 5)
		List<@Valid @NotNull Item> attributes) {

	public record Item(
			@NotNull
			Long attributeId,
			@Schema(description = "Biến thể bắt buộc chọn giá trị cho thuộc tính này")
			boolean required) {
	}

}
