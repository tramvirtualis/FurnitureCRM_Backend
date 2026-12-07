package com.mocan.crm.product;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.SQLRestriction;

import com.mocan.crm.common.entity.BaseEntity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Một phiên bản bán được của sản phẩm (màu, kích thước...). Đơn hàng, tồn kho sẽ trỏ tới biến thể, không trỏ tới sản phẩm.
// Tên ghép từ giá trị thuộc tính đã chọn; loại sản phẩm không có bộ thuộc tính thì tên gõ tự do.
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

	// Id giá trị đã chọn, sắp tăng dần; null khi không chọn thuộc tính nào
	@Column(name = "option_key", length = 200)
	private String optionKey;

	@ElementCollection
	@CollectionTable(name = "product_variant_options", joinColumns = @JoinColumn(name = "variant_id"))
	@BatchSize(size = 100)
	private Set<VariantOption> options = new HashSet<>();

	@Column(name = "deleted_at")
	private Instant deletedAt;

	ProductVariant(Long productId, String sku, BigDecimal price, VariantOptions.Choice choice) {
		this.productId = productId;
		updateDetails(sku, price, choice);
	}

	// sku đã được chuẩn hóa, choice đã được kiểm tra ở service
	void updateDetails(String sku, BigDecimal price, VariantOptions.Choice choice) {
		this.sku = sku;
		this.price = price;
		this.name = choice.name();
		this.optionKey = choice.key();
		// Giữ nguyên collection để Hibernate chỉ xóa / thêm những dòng thay đổi
		this.options.retainAll(choice.options());
		this.options.addAll(choice.options());
	}

	// Tên ghép lại khi giá trị đổi tên hoặc bộ thuộc tính đổi thứ tự
	void rename(String name) {
		this.name = name;
	}

	void softDelete(Instant now) {
		this.deletedAt = now;
	}

}
