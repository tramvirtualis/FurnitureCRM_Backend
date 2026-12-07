package com.mocan.crm.order;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Một dòng hàng. SKU, tên, giá chụp lại lúc lưu đơn để đơn cũ không đổi khi sửa sản phẩm
@Getter
@Entity
@Table(name = "order_lines")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class SalesOrderLine {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "order_id", nullable = false)
	private SalesOrder order;

	@Column(name = "variant_id", nullable = false)
	private Long variantId;

	@Column(name = "warehouse_id", nullable = false)
	private Long warehouseId;

	@Column(nullable = false, length = 50)
	private String sku;

	@Column(name = "product_name", nullable = false, length = 200)
	private String productName;

	@Column(name = "variant_name", nullable = false, length = 150)
	private String variantName;

	@Column(name = "unit_price", nullable = false, precision = 15, scale = 0)
	private BigDecimal unitPrice;

	@Column(nullable = false)
	private int quantity;

	@Column(nullable = false, precision = 15, scale = 0)
	private BigDecimal discount;

	@Column(name = "line_total", nullable = false, precision = 15, scale = 0)
	private BigDecimal lineTotal;

	// discount đã được kiểm không vượt unitPrice x quantity
	SalesOrderLine(Long variantId, Long warehouseId, String sku, String productName, String variantName,
			BigDecimal unitPrice, int quantity, BigDecimal discount) {
		this.variantId = variantId;
		this.warehouseId = warehouseId;
		this.sku = sku;
		this.productName = productName;
		this.variantName = variantName;
		this.unitPrice = unitPrice;
		this.quantity = quantity;
		this.discount = discount;
		this.lineTotal = gross(unitPrice, quantity).subtract(discount);
	}

	static BigDecimal gross(BigDecimal unitPrice, int quantity) {
		return unitPrice.multiply(BigDecimal.valueOf(quantity));
	}

	void attachTo(SalesOrder order) {
		this.order = order;
	}

}
