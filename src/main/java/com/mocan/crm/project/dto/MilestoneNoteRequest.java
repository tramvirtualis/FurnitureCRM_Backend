package com.mocan.crm.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/**
 * Ghi chú khi duyệt (không bắt buộc) hoặc yêu cầu sửa (bắt buộc) một mốc thiết kế.
 */
public record MilestoneNoteRequest(
		@Schema(example = "Khách muốn đổi sofa phòng khách sang màu kem")
		@Size(max = 500)
		String note) {
}
