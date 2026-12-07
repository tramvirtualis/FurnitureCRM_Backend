package com.mocan.crm.inventory;

import org.hibernate.annotations.Immutable;

import com.mocan.crm.common.entity.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Chỉ để đọc. Mọi thay đổi số lượng đi qua InventoryLedger bằng câu SQL có điều kiện,
// không đọc entity rồi ghi lại (tránh bán quá số có khi nhiều request chạy cùng lúc)
@Getter
@Entity
@Immutable
@Table(name = "inventories")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class Inventory extends BaseEntity {

	@Column(name = "warehouse_id", nullable = false)
	private Long warehouseId;

	@Column(name = "variant_id", nullable = false)
	private Long variantId;

	@Column(name = "on_hand", nullable = false)
	private int onHand;

	@Column(nullable = false)
	private int reserved;

}
