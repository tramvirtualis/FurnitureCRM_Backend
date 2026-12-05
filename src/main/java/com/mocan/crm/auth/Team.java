package com.mocan.crm.auth;

import com.mocan.crm.common.entity.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Nhóm kinh doanh / thiết kế. Thành viên là các user có {@code team_id} trỏ tới nhóm;
 * trưởng nhóm (MANAGER) thấy khách và dự án của cả nhóm.
 */
@Getter
@Entity
@Table(name = "teams")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class Team extends BaseEntity {

	@Column(nullable = false, length = 150)
	private String name;

	@Column(name = "manager_id")
	private Long managerId;

	Team(String name, Long managerId) {
		update(name, managerId);
	}

	void update(String name, Long managerId) {
		this.name = name.trim();
		this.managerId = managerId;
	}

}
