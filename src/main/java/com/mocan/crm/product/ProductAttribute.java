package com.mocan.crm.product;

import com.mocan.crm.common.entity.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Thuộc tính dùng chung cho mọi loại sản phẩm (Màu, Kích thước...). Giá trị nằm ở AttributeValue, nạp riêng khi cần.
@Getter
@Entity
@Table(name = "product_attributes")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class ProductAttribute extends BaseEntity {

	@Column(nullable = false, length = 60)
	private String name;

	ProductAttribute(String name) {
		rename(name);
	}

	void rename(String name) {
		this.name = name.trim();
	}

}
