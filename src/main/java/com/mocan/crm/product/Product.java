package com.mocan.crm.product;

import java.time.Instant;

import org.hibernate.annotations.SQLRestriction;

import com.mocan.crm.common.entity.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Sản phẩm đã xóa mềm tự bị loại khỏi mọi truy vấn qua entity này.
// Biến thể giữ productId thay vì quan hệ JPA, nạp riêng khi cần.
@Getter
@Entity
@Table(name = "products")
@SQLRestriction("deleted_at IS NULL")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class Product extends BaseEntity {

	@Column(nullable = false, length = 200)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ProductCategory category;

	private String description;

	// Thông số cố định, không đổi theo biến thể; null là chưa nhập
	@Column(name = "width_cm")
	private Integer widthCm;

	@Column(name = "depth_cm")
	private Integer depthCm;

	@Column(name = "height_cm")
	private Integer heightCm;

	@Column(length = 200)
	private String material;

	@Column(name = "warranty_months")
	private Integer warrantyMonths;

	// Khóa file ảnh chính trong object storage; null là chưa có ảnh
	@Column(name = "image_key", length = 200)
	private String imageKey;

	@Column(name = "deleted_at")
	private Instant deletedAt;

	Product(String name, ProductCategory category, String description) {
		updateDetails(name, category, description);
	}

	void updateDetails(String name, ProductCategory category, String description) {
		this.name = name.trim();
		this.category = category;
		this.description = blankToNull(description);
	}

	void updateSpecs(Integer widthCm, Integer depthCm, Integer heightCm, String material, Integer warrantyMonths) {
		this.widthCm = widthCm;
		this.depthCm = depthCm;
		this.heightCm = heightCm;
		this.material = blankToNull(material);
		this.warrantyMonths = warrantyMonths;
	}

	void changeImage(String imageKey) {
		this.imageKey = imageKey;
	}

	void softDelete(Instant now) {
		this.deletedAt = now;
	}

	private static String blankToNull(String text) {
		return text == null || text.isBlank() ? null : text.trim();
	}

}
