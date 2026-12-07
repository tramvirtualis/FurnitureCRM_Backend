package com.mocan.crm.product;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Giá trị biến thể chọn cho một thuộc tính (một dòng của product_variant_options)
@Getter
@Embeddable
@EqualsAndHashCode
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class VariantOption {

	@Column(name = "attribute_id", nullable = false)
	private Long attributeId;

	@Column(name = "value_id", nullable = false)
	private Long valueId;

}
