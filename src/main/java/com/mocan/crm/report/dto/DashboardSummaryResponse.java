package com.mocan.crm.report.dto;

import java.math.BigDecimal;
import java.util.List;

import com.mocan.crm.customer.CustomerSource;
import com.mocan.crm.payment.PaymentMethod;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Số liệu trang tổng quan trong phạm vi người xem (SALE: của mình, MANAGER: của nhóm, ADMIN: tất cả),
 * lọc thêm theo chi nhánh nếu có chọn.
 * Tiền là tiền thật đã thu: phiếu thu trừ phiếu hoàn, bỏ phiếu đã bị đảo. Tháng tính theo giờ Việt Nam.
 */
public record DashboardSummaryResponse(
		Revenue revenue,
		@Schema(description = "Tiền thu ròng 6 tháng theo hình thức; đủ mọi hình thức, thứ tự cố định")
		List<MethodAmount> revenueByMethod,
		@Schema(description = "Tiền thu ròng 6 tháng theo chi nhánh, nhiều trước; không theo bộ lọc chi nhánh để luôn so sánh được")
		List<StoreAmount> revenueByStore,
		@Schema(description = "Đơn đã xác nhận hoặc đã giao còn tiền chưa thu")
		MoneyCount receivables,
		@Schema(description = "Đơn đã xác nhận, chưa giao", example = "5")
		long ordersAwaitingDelivery,
		@Schema(description = "Đơn đã hủy mà còn giữ tiền khách")
		MoneyCount refundsDue,
		NewCustomers newCustomers,
		@Schema(description = "Khách đang chăm sóc theo nguồn; đủ mọi nguồn, thứ tự cố định")
		List<SourceCount> customersBySource,
		CustomerFunnel customerFunnel,
		OrderCycle orderCycle,
		@Schema(description = "Đơn đã giao trong 6 tháng: tổng phải thu và đã thu")
		CollectionSummary collection,
		@Schema(description = "Tồn kho toàn công ty (hoặc kho của chi nhánh đang lọc), không lọc theo người xem")
		LowStock lowStock,
		Onboarding onboarding) {

	public record Revenue(
			@Schema(description = "6 tháng gần nhất, cũ trước, tháng không có tiền là 0")
			List<MonthlyAmount> months,
			@Schema(example = "137912000")
			BigDecimal thisMonth,
			@Schema(example = "182137000")
			BigDecimal lastMonth) {
	}

	public record MonthlyAmount(
			@Schema(example = "2026-12")
			String month,
			BigDecimal amount) {
	}

	public record MethodAmount(PaymentMethod method, BigDecimal amount) {
	}

	public record StoreAmount(Long storeId, String storeName, BigDecimal amount) {
	}

	public record SourceCount(CustomerSource source, long count) {
	}

	@Schema(description = "Khách tạo trong 6 tháng theo trạng thái hiện tại, và số chuyển thành đã mua theo lịch sử")
	public record CustomerFunnel(
			long total,
			long leads,
			long customers,
			long inactive,
			@Schema(description = "Đổi sang đã mua trong tháng (không tính khách tạo thẳng là đã mua)")
			long convertedThisMonth,
			long convertedLastMonth,
			@Schema(description = "Số ngày trung bình từ lúc tạo khách tới lúc thành đã mua, 6 tháng; null khi chưa có",
					example = "12.5")
			Double avgDaysToConvert) {
	}

	@Schema(description = "Thời gian xử lý đơn trong 6 tháng; null khi chưa có đơn nào để đo")
	public record OrderCycle(
			@Schema(description = "Từ tạo tới xác nhận (ngày)", example = "1.5")
			Double avgDaysToConfirm,
			long confirmedCount,
			@Schema(description = "Từ xác nhận tới giao (ngày)", example = "5.2")
			Double avgDaysToDeliver,
			long deliveredCount) {
	}

	public record CollectionSummary(BigDecimal billed, BigDecimal collected, long orderCount) {
	}

	public record MoneyCount(BigDecimal amount, long orderCount) {
	}

	public record NewCustomers(long thisMonth, long lastMonth) {
	}

	public record LowStock(
			@Schema(description = "Có thể bán từ mức này trở xuống là sắp hết", example = "3")
			int threshold,
			long count,
			@Schema(description = "Tối đa 5 dòng, ít hàng nhất trước")
			List<LowStockItem> items) {
	}

	public record LowStockItem(
			Long variantId,
			String sku,
			Long productId,
			String productName,
			String variantName,
			Long warehouseId,
			String warehouseName,
			@Schema(description = "Đang có trừ đang giữ", example = "2")
			int available) {
	}

	@Schema(description = "Các bước khởi đầu đã làm chưa, để gợi ý việc tiếp theo cho công ty mới")
	public record Onboarding(boolean hasProducts, boolean hasStock, boolean hasOrders) {
	}

}
