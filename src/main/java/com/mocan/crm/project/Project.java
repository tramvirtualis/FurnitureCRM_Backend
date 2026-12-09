package com.mocan.crm.project;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.mocan.crm.common.entity.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Dự án trọn gói. Không xóa; dừng giữa chừng thì hủy kèm lý do
@Getter
@Entity
@Table(name = "projects")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class Project extends BaseEntity {

	@Column(nullable = false, length = 200)
	private String name;

	@Column(name = "customer_id", nullable = false)
	private Long customerId;

	// Sale phụ trách khách lúc tạo dự án (khách chưa chia thì là người tạo)
	@Column(name = "owner_id", nullable = false)
	private Long ownerId;

	@Column(name = "designer_id")
	private Long designerId;

	// Chi nhánh nhận dự án
	@Column(name = "store_id", nullable = false)
	private Long storeId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ProjectType type;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ProjectStage stage;

	// Lúc vào giai đoạn hiện tại, để biết dự án đang nằm ở giai đoạn này bao lâu
	@Column(name = "stage_entered_at", nullable = false)
	private Instant stageEnteredAt;

	@Column(length = 500)
	private String address;

	private BigDecimal budget;

	@Column(name = "expected_handover_date")
	private LocalDate expectedHandoverDate;

	@Column(length = 2000)
	private String description;

	@Column(name = "cancel_reason", length = 500)
	private String cancelReason;

	// Có từ lúc bàn giao thi công
	@Column(name = "warranty_until")
	private LocalDate warrantyUntil;

	@Column(name = "created_by", nullable = false, updatable = false)
	private Long createdBy;

	Project(ProjectType type, Long customerId, Long ownerId, Long createdBy, Instant now) {
		this.type = type;
		this.customerId = customerId;
		this.ownerId = ownerId;
		this.createdBy = createdBy;
		this.stage = ProjectStage.SURVEY;
		this.stageEnteredAt = now;
	}

	static String codeOf(Long id) {
		return id == null ? null : String.format("DA%06d", id);
	}

	// Service đã kiểm dự án còn ở giai đoạn chung của hai loại
	void changeType(ProjectType type) {
		this.type = type;
	}

	void assignStore(Long storeId) {
		this.storeId = storeId;
	}

	void updateDetails(String name, Long designerId, String address, BigDecimal budget, LocalDate expectedHandoverDate,
			String description) {
		this.name = name.trim();
		this.designerId = designerId;
		this.address = blankToNull(address);
		this.budget = budget;
		this.expectedHandoverDate = expectedHandoverDate;
		this.description = blankToNull(description);
	}

	void moveTo(ProjectStage next, Instant now) {
		this.stage = next;
		this.stageEnteredAt = now;
	}

	void handOver(Instant now, LocalDate warrantyUntil) {
		moveTo(ProjectStage.HANDOVER, now);
		this.warrantyUntil = warrantyUntil;
	}

	void cancel(String reason, Instant now) {
		moveTo(ProjectStage.CANCELLED, now);
		this.cancelReason = reason.trim();
	}

	private static String blankToNull(String text) {
		return text == null || text.isBlank() ? null : text.trim();
	}

}
