package com.mocan.crm.inventory;

import com.mocan.crm.common.entity.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Kho hoặc showroom có giữ hàng. Không xóa, chỉ ngừng dùng (thẻ kho cũ vẫn trỏ tới)
@Getter
@Entity
@Table(name = "warehouses")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class Warehouse extends BaseEntity {

	@Column(nullable = false, length = 30)
	private String code;

	@Column(nullable = false, length = 150)
	private String name;

	private String address;

	@Column(nullable = false)
	private boolean active = true;

	Warehouse(String code, String name, String address) {
		updateDetails(code, name, address);
	}

	// code đã được chuẩn hóa ở service
	void updateDetails(String code, String name, String address) {
		this.code = code;
		this.name = name.trim();
		this.address = address == null || address.isBlank() ? null : address.trim();
	}

	void setActive(boolean active) {
		this.active = active;
	}

}
