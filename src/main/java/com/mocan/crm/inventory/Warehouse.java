package com.mocan.crm.inventory;

import com.mocan.crm.common.entity.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Kho hoặc showroom có giữ hàng. Không xóa, chỉ ngừng dùng (thẻ kho cũ vẫn trỏ tới).
// Thuộc một chi nhánh; kho tổng thì không thuộc chi nhánh nào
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

	@Column(name = "store_id")
	private Long storeId;

	@Column(nullable = false)
	private boolean active = true;

	Warehouse(String code, String name, String address, Long storeId) {
		updateDetails(code, name, address, storeId);
	}

	// code đã được chuẩn hóa ở service
	void updateDetails(String code, String name, String address, Long storeId) {
		this.code = code;
		this.name = name.trim();
		this.address = address == null || address.isBlank() ? null : address.trim();
		this.storeId = storeId;
	}

	void setActive(boolean active) {
		this.active = active;
	}

}
