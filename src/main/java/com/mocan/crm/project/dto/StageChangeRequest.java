package com.mocan.crm.project.dto;

import java.time.LocalDate;

import com.mocan.crm.project.ProjectStage;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Chuyển sang giai đoạn liền sau, hoặc lùi về giai đoạn liền trước (phải ghi lý do). Hủy dùng API riêng.
 */
public record StageChangeRequest(
		@NotNull
		ProjectStage stage,

		@Schema(description = "Bắt buộc khi lùi giai đoạn", example = "Khách đổi mặt bằng, khảo sát lại")
		@Size(max = 500)
		String note,

		@Schema(description = "Chỉ dùng khi bàn giao thi công: hạn bảo hành, bỏ trống là 12 tháng từ hôm nay",
				example = "2027-12-31")
		LocalDate warrantyUntil) {
}
