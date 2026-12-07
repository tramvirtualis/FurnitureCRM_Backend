package com.mocan.crm.inventory;

import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/**
 * Thay đổi số lượng tồn bằng một câu SQL có điều kiện, chạy trong transaction của service gọi tới.
 * Không đọc rồi ghi trong Java: PostgreSQL khóa dòng khi UPDATE và kiểm lại điều kiện,
 * nên hai request cùng lấy những chiếc cuối cùng thì chỉ một bên thành công.
 */
@Component
@RequiredArgsConstructor
class InventoryLedger {

	private final NamedParameterJdbcTemplate jdbc;

	record Level(int onHand, int reserved) {
	}

	// Tăng số đang có; chưa có dòng tồn thì tạo. Trả về số đang có sau khi tăng
	int increase(long warehouseId, long variantId, int quantity) {
		return jdbc.queryForObject("""
				INSERT INTO inventories (warehouse_id, variant_id, on_hand) VALUES (:warehouseId, :variantId, :quantity)
				ON CONFLICT (warehouse_id, variant_id) DO UPDATE
				SET on_hand = inventories.on_hand + :quantity, version = inventories.version + 1, updated_at = now()
				RETURNING on_hand
				""", params(warehouseId, variantId, quantity), Integer.class);
	}

	// Giảm số đang có nếu đủ hàng có thể bán (không đụng vào hàng đã giữ cho đơn); rỗng là không đủ
	OptionalInt decrease(long warehouseId, long variantId, int quantity) {
		List<Integer> result = jdbc.queryForList("""
				UPDATE inventories
				SET on_hand = on_hand - :quantity, version = version + 1, updated_at = now()
				WHERE warehouse_id = :warehouseId AND variant_id = :variantId AND on_hand - reserved >= :quantity
				RETURNING on_hand
				""", params(warehouseId, variantId, quantity), Integer.class);
		return result.isEmpty() ? OptionalInt.empty() : OptionalInt.of(result.get(0));
	}

	// Khóa dòng tồn tới hết transaction (tạo dòng 0 nếu chưa có), để đọc rồi quyết định như kiểm kê
	Level lock(long warehouseId, long variantId) {
		Map<String, Object> params = params(warehouseId, variantId, 0);
		jdbc.update("""
				INSERT INTO inventories (warehouse_id, variant_id) VALUES (:warehouseId, :variantId)
				ON CONFLICT (warehouse_id, variant_id) DO NOTHING
				""", params);
		return jdbc.queryForObject("""
				SELECT on_hand, reserved FROM inventories
				WHERE warehouse_id = :warehouseId AND variant_id = :variantId
				FOR UPDATE
				""", params, (rs, i) -> new Level(rs.getInt("on_hand"), rs.getInt("reserved")));
	}

	// Chỉ gọi sau lock(); trả về số đang có mới
	int setOnHand(long warehouseId, long variantId, int onHand) {
		return jdbc.queryForObject("""
				UPDATE inventories SET on_hand = :quantity, version = version + 1, updated_at = now()
				WHERE warehouse_id = :warehouseId AND variant_id = :variantId
				RETURNING on_hand
				""", params(warehouseId, variantId, onHand), Integer.class);
	}

	// Giao hàng đã giữ cho đơn: trừ cả số đang có lẫn số đang giữ; rỗng là không có đủ hàng đang giữ
	OptionalInt consumeReserved(long warehouseId, long variantId, int quantity) {
		List<Integer> result = jdbc.queryForList("""
				UPDATE inventories
				SET on_hand = on_hand - :quantity, reserved = reserved - :quantity,
					version = version + 1, updated_at = now()
				WHERE warehouse_id = :warehouseId AND variant_id = :variantId AND reserved >= :quantity
				RETURNING on_hand
				""", params(warehouseId, variantId, quantity), Integer.class);
		return result.isEmpty() ? OptionalInt.empty() : OptionalInt.of(result.get(0));
	}

	boolean reserve(long warehouseId, long variantId, int quantity) {
		return jdbc.update("""
				UPDATE inventories SET reserved = reserved + :quantity, version = version + 1, updated_at = now()
				WHERE warehouse_id = :warehouseId AND variant_id = :variantId AND on_hand - reserved >= :quantity
				""", params(warehouseId, variantId, quantity)) == 1;
	}

	boolean release(long warehouseId, long variantId, int quantity) {
		return jdbc.update("""
				UPDATE inventories SET reserved = reserved - :quantity, version = version + 1, updated_at = now()
				WHERE warehouse_id = :warehouseId AND variant_id = :variantId AND reserved >= :quantity
				""", params(warehouseId, variantId, quantity)) == 1;
	}

	private static Map<String, Object> params(long warehouseId, long variantId, int quantity) {
		return Map.of("warehouseId", warehouseId, "variantId", variantId, "quantity", quantity);
	}

}
