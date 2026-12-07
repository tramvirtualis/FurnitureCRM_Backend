package com.mocan.crm.product;

import com.mocan.crm.common.entity.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Một thuộc tính trong bộ thuộc tính của loại sản phẩm. Sửa bộ là thay cả bộ nên không có hàm sửa.
@Getter
@Entity
@Table(name = "category_attributes")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class CategoryAttribute extends BaseEntity {

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private ProductCategory category;

	@Column(name = "attribute_id", nullable = false, updatable = false)
	private Long attributeId;

	// Thứ tự ghép tên biến thể, bắt đầu từ 1
	@Column(nullable = false, updatable = false)
	private int position;

	@Column(nullable = false, updatable = false)
	private boolean required;

	CategoryAttribute(ProductCategory category, Long attributeId, int position, boolean required) {
		this.category = category;
		this.attributeId = attributeId;
		this.position = position;
		this.required = required;
	}

}
