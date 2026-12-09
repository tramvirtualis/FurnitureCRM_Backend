package com.mocan.crm.project.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.mocan.crm.project.ProjectType;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Tạo và sửa dự án. Sale phụ trách lấy theo người phụ trách khách, không gửi lên.
 */
public record ProjectRequest(
		@Schema(example = "Căn hộ Vinhomes Central Park 3PN")
		@NotBlank @Size(max = 200)
		String name,

		@Schema(description = "Để trống: tạo mới là thiết kế và thi công, sửa thì giữ nguyên. "
				+ "Chỉ đổi được khi dự án còn ở khảo sát hoặc thiết kế")
		ProjectType type,

		@Schema(description = "Khách phải nằm trong phạm vi của người tạo; không đổi được sau khi tạo")
		@NotNull
		Long customerId,

		@Schema(description = "Chi nhánh nhận dự án; để trống thì lấy chi nhánh của sale phụ trách (sửa thì giữ nguyên)",
				example = "1")
		Long storeId,

		@Schema(description = "Nhà thiết kế (vai trò DESIGNER, đang hoạt động); để trống là chưa giao")
		Long designerId,

		@Schema(description = "Địa chỉ dự án", example = "Toà Landmark 3, Vinhomes Central Park, Bình Thạnh")
		@Size(max = 500)
		String address,

		@Schema(description = "Ngân sách khách dự kiến (VND)", example = "450000000")
		@PositiveOrZero @Digits(integer = 15, fraction = 0)
		BigDecimal budget,

		@Schema(example = "2027-03-15")
		LocalDate expectedHandoverDate,

		@Size(max = 2000)
		String description) {
}
