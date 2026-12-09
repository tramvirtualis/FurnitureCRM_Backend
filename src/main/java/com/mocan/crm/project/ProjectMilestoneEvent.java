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

// Một lần khách duyệt hoặc yêu cầu sửa một mốc thiết kế. Chỉ thêm, không sửa, không xóa
@Getter
@Entity
@Table(name = "project_milestone_events")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class ProjectMilestoneEvent {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "project_id", nullable = false, updatable = false)
	private Long projectId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private DesignMilestone milestone;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private MilestoneEventType type;

	@Column(length = 500, updatable = false)
	private String note;

	@Column(name = "created_by", nullable = false, updatable = false)
	private Long createdBy;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	ProjectMilestoneEvent(Long projectId, DesignMilestone milestone, MilestoneEventType type, String note,
			Long createdBy, Instant createdAt) {
		this.projectId = projectId;
		this.milestone = milestone;
		this.type = type;
		this.note = note == null || note.isBlank() ? null : note.trim();
		this.createdBy = createdBy;
		this.createdAt = createdAt;
	}

}
