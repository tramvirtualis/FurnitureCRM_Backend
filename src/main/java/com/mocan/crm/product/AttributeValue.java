package com.mocan.crm.product;

import com.mocan.crm.common.entity.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Một giá trị của thuộc tính (Xám, 2m4...). Đã có biến thể dùng thì chỉ ngừng dùng, không xóa.
@Getter
@Entity
@Table(name = "product_attribute_values")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class AttributeValue extends BaseEntity {

	@Column(name = "attribute_id", nullable = false, updatable = false)
	private Long attributeId;

	@Column(nullable = false, length = 60)
	private String value;

	@Column(nullable = false)
	private int position;

	@Column(nullable = false)
	private boolean active;

	AttributeValue(Long attributeId, String value, int position) {
		this.attributeId = attributeId;
		this.position = position;
		this.active = true;
		rename(value);
	}

	void rename(String value) {
		this.value = value.trim();
	}

	void setActive(boolean active) {
		this.active = active;
	}

}
