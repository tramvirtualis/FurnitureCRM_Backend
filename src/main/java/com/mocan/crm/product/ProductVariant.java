package com.mocan.crm.product;

import java.math.BigDecimal;
import java.time.Instant;

import org.hibernate.annotations.SQLRestriction;

import com.mocan.crm.common.entity.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Một phiên bản bán được của sản phẩm (màu, kích thước...). Đơn hàng, tồn kho sẽ trỏ tới biến thể, không trỏ tới sản phẩm.
@Getter
@Entity
@Table(name = "product_variants")
@SQLRestriction("deleted_at IS NULL")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class ProductVariant extends BaseEntity {

	@Column(name = "product_id", nullable = false, updatable = false)
	private Long productId;

	@Column(nullable = false, length = 50)
	private String sku;

	@Column(nullable = false, length = 150)
	private String name;

	@Column(nullable = false, precision = 15, scale = 0)
	private BigDecimal price;

	@Column(name = "deleted_at")
	private Instant deletedAt;

	ProductVariant(Long productId, String sku, String name, BigDecimal price) {
		this.productId = productId;
		updateDetails(sku, name, price);
	}

	// sku đã được chuẩn hóa ở service
	void updateDetails(String sku, String name, BigDecimal price) {
		this.sku = sku;
		this.name = name.trim();
		this.price = price;
	}

	void softDelete(Instant now) {
		this.deletedAt = now;
	}

}
