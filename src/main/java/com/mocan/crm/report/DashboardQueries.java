package com.mocan.crm.report;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import com.mocan.crm.report.dto.DashboardSummaryResponse.CollectionSummary;
import com.mocan.crm.report.dto.DashboardSummaryResponse.LowStockItem;
import com.mocan.crm.report.dto.DashboardSummaryResponse.MoneyCount;
import com.mocan.crm.report.dto.DashboardSummaryResponse.StoreAmount;

import lombok.RequiredArgsConstructor;

/**
 * Truy vấn tổng hợp cho trang tổng quan, viết native SQL để database tự cộng thay vì nạp từng đơn.
 * Phạm vi theo người phụ trách đơn / khách và theo chi nhánh (xem {@link Scope}).
 */
@Component
@RequiredArgsConstructor
class DashboardQueries {

	// Số đã thu ròng của từng đơn: thu trừ hoàn, bỏ phiếu đảo và phiếu đã bị đảo (khớp PaymentService)
	private static final String NET_PAID = """
			WITH paid AS (
			  SELECT p.source_id AS order_id,
			         SUM(CASE p.type WHEN 'RECEIPT' THEN p.amount ELSE -p.amount END) AS net
			  FROM payments p
			  WHERE p.source_type = 'ORDER' AND p.type IN ('RECEIPT', 'REFUND')
			    AND NOT EXISTS (SELECT 1 FROM payments v WHERE v.reversal_of_id = p.id)
			  GROUP BY p.source_id
			)
			""";
	private static final String ORDER_SCOPE =
			"(:allOwners OR o.owner_id IN (:owners)) AND (:allStores OR o.store_id = :storeId)";
	// Khách chưa có chi nhánh riêng: thuộc chi nhánh của nhóm sale phụ trách
	private static final String CUSTOMER_SCOPE = """
			(:allOwners OR c.owner_id IN (:owners))
			  AND (:allStores OR c.owner_id IN (
			    SELECT u.id FROM users u JOIN teams t ON t.id = u.team_id WHERE t.store_id = :storeId))
			""";
	// Chỉ biến thể, sản phẩm còn bán ở kho đang dùng
	private static final String LOW_STOCK_FROM = """
			FROM inventories i
			JOIN product_variants v ON v.id = i.variant_id AND v.deleted_at IS NULL
			JOIN products p ON p.id = v.product_id AND p.deleted_at IS NULL
			JOIN warehouses w ON w.id = i.warehouse_id AND w.active
			WHERE i.on_hand - i.reserved <= :threshold AND (:allStores OR w.store_id = :storeId)
			""";

	// Lần đổi sang đã mua trong [from, to); khách tạo thẳng là đã mua (from_status null) không tính
	private static final String CONVERSIONS = """
			FROM customer_status_changes h JOIN customers c ON c.id = h.customer_id
			WHERE h.to_status = 'CUSTOMER' AND h.from_status IS NOT NULL
			  AND h.changed_at >= :from AND h.changed_at < :to
			  AND c.deleted_at IS NULL AND """ + CUSTOMER_SCOPE;

	private final NamedParameterJdbcTemplate jdbc;

	// Tiền thu ròng theo tháng (giờ Việt Nam) từ mốc from, khóa "YYYY-MM"
	Map<String, BigDecimal> revenueByMonth(Scope scope, Instant from) {
		String sql = """
				SELECT to_char(p.paid_at AT TIME ZONE 'Asia/Ho_Chi_Minh', 'YYYY-MM') AS month,
				       SUM(CASE p.type WHEN 'RECEIPT' THEN p.amount ELSE -p.amount END) AS amount
				FROM payments p
				JOIN orders o ON p.source_type = 'ORDER' AND o.id = p.source_id
				WHERE p.type IN ('RECEIPT', 'REFUND')
				  AND NOT EXISTS (SELECT 1 FROM payments v WHERE v.reversal_of_id = p.id)
				  AND p.paid_at >= :from
				  AND """ + ORDER_SCOPE + """

				GROUP BY 1
				""";
		return jdbc.query(sql, params(scope).addValue("from", Timestamp.from(from)),
				(rs, i) -> Map.entry(rs.getString("month"), rs.getBigDecimal("amount")))
				.stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
	}

	// Tiền thu ròng theo hình thức từ mốc from (phiếu hoàn trừ vào đúng hình thức của nó)
	Map<String, BigDecimal> revenueByMethod(Scope scope, Instant from) {
		String sql = """
				SELECT p.method, SUM(CASE p.type WHEN 'RECEIPT' THEN p.amount ELSE -p.amount END) AS amount
				FROM payments p
				JOIN orders o ON p.source_type = 'ORDER' AND o.id = p.source_id
				WHERE p.type IN ('RECEIPT', 'REFUND')
				  AND NOT EXISTS (SELECT 1 FROM payments v WHERE v.reversal_of_id = p.id)
				  AND p.paid_at >= :from
				  AND """ + ORDER_SCOPE + """

				GROUP BY p.method
				""";
		return jdbc.query(sql, params(scope).addValue("from", Timestamp.from(from)),
				(rs, i) -> Map.entry(rs.getString("method"), rs.getBigDecimal("amount")))
				.stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
	}

	// Khách chưa xóa theo nguồn, theo người phụ trách
	Map<String, Long> customersBySource(Scope scope) {
		String sql = """
				SELECT c.source, COUNT(*) AS customers FROM customers c
				WHERE c.deleted_at IS NULL AND """ + CUSTOMER_SCOPE + """
				GROUP BY c.source
				""";
		return jdbc.query(sql, params(scope), (rs, i) -> Map.entry(rs.getString("source"), rs.getLong("customers")))
				.stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
	}

	// Khách tạo từ mốc from theo trạng thái hiện tại, khóa là tên trạng thái
	Map<String, Long> customerCohort(Scope scope, Instant from) {
		String sql = """
				SELECT c.status, COUNT(*) AS customers FROM customers c
				WHERE c.deleted_at IS NULL AND c.created_at >= :from AND """ + CUSTOMER_SCOPE + """
				GROUP BY c.status
				""";
		return jdbc.query(sql, params(scope).addValue("from", Timestamp.from(from)),
				(rs, i) -> Map.entry(rs.getString("status"), rs.getLong("customers")))
				.stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
	}

	long conversions(Scope scope, Instant from, Instant to) {
		return count("SELECT COUNT(*) " + CONVERSIONS, period(scope, from, to));
	}

	// Số ngày trung bình từ lúc tạo khách tới lúc đổi sang đã mua; null khi chưa có lần nào
	Double avgDaysToConvert(Scope scope, Instant from, Instant to) {
		return jdbc.queryForObject(
				"SELECT AVG(EXTRACT(EPOCH FROM (h.changed_at - c.created_at)) / 86400) " + CONVERSIONS,
				period(scope, from, to), Double.class);
	}

	// Số ngày trung bình từ tạo tới xác nhận, các đơn xác nhận từ mốc from
	Double avgDaysToConfirm(Scope scope, Instant from) {
		return jdbc.queryForObject("SELECT AVG(EXTRACT(EPOCH FROM (o.confirmed_at - o.created_at)) / 86400) "
				+ "FROM orders o WHERE o.confirmed_at >= :from AND " + ORDER_SCOPE,
				params(scope).addValue("from", Timestamp.from(from)), Double.class);
	}

	long confirmedCount(Scope scope, Instant from) {
		return count("SELECT COUNT(*) FROM orders o WHERE o.confirmed_at >= :from AND " + ORDER_SCOPE,
				params(scope).addValue("from", Timestamp.from(from)));
	}

	// Số ngày trung bình từ xác nhận tới giao, các đơn giao từ mốc from
	Double avgDaysToDeliver(Scope scope, Instant from) {
		return jdbc.queryForObject("SELECT AVG(EXTRACT(EPOCH FROM (o.delivered_at - o.confirmed_at)) / 86400) "
				+ "FROM orders o WHERE o.delivered_at >= :from AND " + ORDER_SCOPE,
				params(scope).addValue("from", Timestamp.from(from)), Double.class);
	}

	long deliveredCount(Scope scope, Instant from) {
		return count("SELECT COUNT(*) FROM orders o WHERE o.delivered_at >= :from AND " + ORDER_SCOPE,
				params(scope).addValue("from", Timestamp.from(from)));
	}

	// Đơn giao từ mốc from: tổng tiền đơn và số đã thu ròng của chính các đơn đó
	CollectionSummary collection(Scope scope, Instant from) {
		String sql = NET_PAID + """
				SELECT COALESCE(SUM(o.total), 0) AS billed, COALESCE(SUM(COALESCE(paid.net, 0)), 0) AS collected,
				       COUNT(*) AS orders
				FROM orders o LEFT JOIN paid ON paid.order_id = o.id
				WHERE o.status = 'DELIVERED' AND o.delivered_at >= :from
				  AND """ + ORDER_SCOPE;
		return jdbc.queryForObject(sql, params(scope).addValue("from", Timestamp.from(from)),
				(rs, i) -> new CollectionSummary(rs.getBigDecimal("billed"), rs.getBigDecimal("collected"),
						rs.getLong("orders")));
	}

	MoneyCount receivables(Scope scope) {
		String sql = NET_PAID + """
				SELECT COALESCE(SUM(o.total - COALESCE(paid.net, 0)), 0) AS amount, COUNT(*) AS orders
				FROM orders o LEFT JOIN paid ON paid.order_id = o.id
				WHERE o.status IN ('CONFIRMED', 'DELIVERED') AND o.total > COALESCE(paid.net, 0)
				  AND """ + ORDER_SCOPE;
		return jdbc.queryForObject(sql, params(scope),
				(rs, i) -> new MoneyCount(rs.getBigDecimal("amount"), rs.getLong("orders")));
	}

	MoneyCount refundsDue(Scope scope) {
		String sql = NET_PAID + """
				SELECT COALESCE(SUM(paid.net), 0) AS amount, COUNT(*) AS orders
				FROM orders o JOIN paid ON paid.order_id = o.id
				WHERE o.status = 'CANCELLED' AND paid.net > 0
				  AND """ + ORDER_SCOPE;
		return jdbc.queryForObject(sql, params(scope),
				(rs, i) -> new MoneyCount(rs.getBigDecimal("amount"), rs.getLong("orders")));
	}

	long ordersAwaitingDelivery(Scope scope) {
		return count("SELECT COUNT(*) FROM orders o WHERE o.status = 'CONFIRMED' AND " + ORDER_SCOPE, params(scope));
	}

	boolean hasOrders(Scope scope) {
		return exists("SELECT EXISTS (SELECT 1 FROM orders o WHERE " + ORDER_SCOPE + ")", params(scope));
	}

	// Khách tạo trong [from, to), theo người phụ trách
	long newCustomers(Scope scope, Instant from, Instant to) {
		return count("""
				SELECT COUNT(*) FROM customers c
				WHERE c.deleted_at IS NULL AND c.created_at >= :from AND c.created_at < :to
				  AND """ + CUSTOMER_SCOPE, params(scope).addValue("from", Timestamp.from(from)).addValue("to", Timestamp.from(to)));
	}

	// Hàng sắp hết ở kho của chi nhánh đang lọc; không lọc người phụ trách vì tồn kho là số chung
	long lowStockCount(Scope scope, int threshold) {
		return count("SELECT COUNT(*) " + LOW_STOCK_FROM, params(scope).addValue("threshold", threshold));
	}

	List<LowStockItem> lowStockItems(Scope scope, int threshold, int limit) {
		String sql = """
				SELECT v.id AS variant_id, v.sku, p.id AS product_id, p.name AS product_name, v.name AS variant_name,
				       w.id AS warehouse_id, w.name AS warehouse_name, i.on_hand - i.reserved AS available
				""" + LOW_STOCK_FROM + """
				ORDER BY available, p.name, v.sku
				LIMIT :limit
				""";
		return jdbc.query(sql, params(scope).addValue("threshold", threshold).addValue("limit", limit),
				(rs, i) -> new LowStockItem(rs.getLong("variant_id"), rs.getString("sku"), rs.getLong("product_id"),
						rs.getString("product_name"), rs.getString("variant_name"), rs.getLong("warehouse_id"),
						rs.getString("warehouse_name"), rs.getInt("available")));
	}

	// Tiền thu ròng theo chi nhánh từ mốc from, trong phạm vi người xem nhưng không theo bộ lọc chi nhánh
	// (để luôn so được các chi nhánh với nhau). Đủ chi nhánh đang hoạt động, kể cả chưa thu đồng nào
	List<StoreAmount> revenueByStore(Scope scope, Instant from) {
		String sql = """
				SELECT s.id, s.name, COALESCE(r.amount, 0) AS amount
				FROM stores s
				LEFT JOIN (
				  SELECT o.store_id, SUM(CASE p.type WHEN 'RECEIPT' THEN p.amount ELSE -p.amount END) AS amount
				  FROM payments p
				  JOIN orders o ON p.source_type = 'ORDER' AND o.id = p.source_id
				  WHERE p.type IN ('RECEIPT', 'REFUND')
				    AND NOT EXISTS (SELECT 1 FROM payments v WHERE v.reversal_of_id = p.id)
				    AND p.paid_at >= :from
				    AND (:allOwners OR o.owner_id IN (:owners))
				  GROUP BY o.store_id
				) r ON r.store_id = s.id
				WHERE s.active OR r.amount IS NOT NULL
				ORDER BY amount DESC, s.name, s.id
				""";
		return jdbc.query(sql, params(scope).addValue("from", Timestamp.from(from)),
				(rs, i) -> new StoreAmount(rs.getLong("id"), rs.getString("name"), rs.getBigDecimal("amount")));
	}

	boolean hasProducts() {
		return exists("SELECT EXISTS (SELECT 1 FROM products WHERE deleted_at IS NULL)", new MapSqlParameterSource());
	}

	boolean hasStock() {
		return exists("SELECT EXISTS (SELECT 1 FROM inventories WHERE on_hand > 0)", new MapSqlParameterSource());
	}

	// ----- Nội bộ -----

	/**
	 * Phạm vi số liệu.
	 *
	 * @param owners người phụ trách được xem; null là xem tất cả
	 * @param storeId chi nhánh đang lọc; null là mọi chi nhánh
	 */
	record Scope(Set<Long> owners, Long storeId) {
	}

	// IN () rỗng là lỗi SQL nên khi xem tất cả vẫn truyền một id không tồn tại
	private static MapSqlParameterSource params(Scope scope) {
		Set<Long> owners = scope.owners();
		Collection<Long> ids = owners == null || owners.isEmpty() ? List.of(-1L) : owners;
		return new MapSqlParameterSource("allOwners", owners == null).addValue("owners", ids)
				.addValue("allStores", scope.storeId() == null)
				.addValue("storeId", scope.storeId() == null ? -1L : scope.storeId());
	}

	private static MapSqlParameterSource period(Scope scope, Instant from, Instant to) {
		return params(scope).addValue("from", Timestamp.from(from)).addValue("to", Timestamp.from(to));
	}

	private long count(String sql, MapSqlParameterSource params) {
		Long value = jdbc.queryForObject(sql, params, Long.class);
		return value == null ? 0 : value;
	}

	private boolean exists(String sql, MapSqlParameterSource params) {
		return Boolean.TRUE.equals(jdbc.queryForObject(sql, params, Boolean.class));
	}

}
