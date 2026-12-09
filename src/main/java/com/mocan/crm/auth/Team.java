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
 * trưởng nhóm (MANAGER) thấy khách và dự án của cả nhóm. Mỗi nhóm thuộc đúng một chi nhánh.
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

	@Column(name = "store_id", nullable = false)
	private Long storeId;

	Team(String name, Long managerId, Long storeId) {
		update(name, managerId, storeId);
	}

	void update(String name, Long managerId, Long storeId) {
		this.name = name.trim();
		this.managerId = managerId;
		this.storeId = storeId;
	}

}
