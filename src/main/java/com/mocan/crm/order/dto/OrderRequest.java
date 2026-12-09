package com.mocan.crm.order.dto;

import java.math.BigDecimal;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Tạo hoặc sửa đơn nháp. Sửa là thay toàn bộ các dòng; tiền do backend tính lại.
 */
public record OrderRequest(
		@NotNull
		Long customerId,

		@Schema(description = "Chi nhánh bán; để trống thì lấy chi nhánh của sale phụ trách (sửa đơn thì giữ nguyên)",
				example = "1")
		Long storeId,

		@Schema(description = "Giảm giá trên tổng đơn (VND), bỏ trống là 0", example = "200000")
		@PositiveOrZero @Digits(integer = 15, fraction = 0)
		BigDecimal discount,

		@Schema(example = "Giao giờ hành chính, gọi trước 30 phút")
		@Size(max = 1000)
		String note,

		@NotEmpty @Size(max = 100)
		List<@Valid @NotNull OrderLineRequest> lines) {
}
