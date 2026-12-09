package com.mocan.crm.project;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Một lần tạo dự án (fromStage null) hoặc chuyển giai đoạn. Chỉ thêm, không sửa, không xóa
@Getter
@Entity
@Table(name = "project_stage_changes")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class ProjectStageChange {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "project_id", nullable = false, updatable = false)
	private Long projectId;

	@Enumerated(EnumType.STRING)
	@Column(name = "from_stage", updatable = false)
	private ProjectStage fromStage;

	@Enumerated(EnumType.STRING)
	@Column(name = "to_stage", nullable = false, updatable = false)
	private ProjectStage toStage;

	@Column(length = 500, updatable = false)
	private String note;

	@Column(name = "changed_by", nullable = false, updatable = false)
	private Long changedBy;

	@Column(name = "changed_at", nullable = false, updatable = false)
	private Instant changedAt;

	ProjectStageChange(Long projectId, ProjectStage fromStage, ProjectStage toStage, String note, Long changedBy,
			Instant changedAt) {
		this.projectId = projectId;
		this.fromStage = fromStage;
		this.toStage = toStage;
		this.note = note == null || note.isBlank() ? null : note.trim();
		this.changedBy = changedBy;
		this.changedAt = changedAt;
	}

}
