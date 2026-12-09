package com.mocan.crm.store;

import com.mocan.crm.common.entity.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Chi nhánh. Không xóa, chỉ ngừng hoạt động (đơn, dự án cũ vẫn trỏ tới)
@Getter
@Entity
@Table(name = "stores")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class Store extends BaseEntity {

	@Column(nullable = false, length = 30)
	private String code;

	@Column(nullable = false, length = 150)
	private String name;

	private String address;

	private String phone;

	@Column(name = "opening_hours")
	private String openingHours;

	@Column(nullable = false)
	private boolean active = true;

	Store(String code, String name, String address, String phone, String openingHours) {
		updateDetails(code, name, address, phone, openingHours);
	}

	// code đã được chuẩn hóa ở service
	void updateDetails(String code, String name, String address, String phone, String openingHours) {
		this.code = code;
		this.name = name.trim();
		this.address = blankToNull(address);
		this.phone = blankToNull(phone);
		this.openingHours = blankToNull(openingHours);
	}

	void setActive(boolean active) {
		this.active = active;
	}

	private static String blankToNull(String text) {
		return text == null || text.isBlank() ? null : text.trim();
	}

}
