package com.mocan.crm.report;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mocan.crm.auth.CurrentUser;
import com.mocan.crm.auth.Role;
import com.mocan.crm.auth.UserService;
import com.mocan.crm.customer.CustomerSource;
import com.mocan.crm.customer.CustomerStatus;
import com.mocan.crm.payment.PaymentMethod;
import com.mocan.crm.report.DashboardQueries.Scope;
import com.mocan.crm.report.dto.DashboardSummaryResponse;
import com.mocan.crm.report.dto.DashboardSummaryResponse.CustomerFunnel;
import com.mocan.crm.report.dto.DashboardSummaryResponse.LowStock;
import com.mocan.crm.report.dto.DashboardSummaryResponse.MethodAmount;
import com.mocan.crm.report.dto.DashboardSummaryResponse.MonthlyAmount;
import com.mocan.crm.report.dto.DashboardSummaryResponse.NewCustomers;
import com.mocan.crm.report.dto.DashboardSummaryResponse.Onboarding;
import com.mocan.crm.report.dto.DashboardSummaryResponse.OrderCycle;
import com.mocan.crm.report.dto.DashboardSummaryResponse.Revenue;
import com.mocan.crm.report.dto.DashboardSummaryResponse.SourceCount;

import lombok.RequiredArgsConstructor;

/**
 * Số liệu trang tổng quan. Phạm vi như đơn hàng và khách hàng: ADMIN thấy tất cả, MANAGER thấy của các nhóm
 * mình quản lý, SALE thấy của mình. Tồn kho là số chung của công ty nên không lọc theo người xem.
 * Chọn chi nhánh thì mọi số liệu chỉ tính đơn, khách (theo nhóm của sale phụ trách) và kho của chi nhánh đó.
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

	static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	static final int REVENUE_MONTHS = 6;
	// Khớp frontend (LOW_STOCK_THRESHOLD). Chưa có mức tồn tối thiểu riêng từng sản phẩm
	static final int LOW_STOCK_THRESHOLD = 3;
	static final int LOW_STOCK_ITEMS = 5;

	private final DashboardQueries queries;
	private final UserService userService;
	private final Clock clock;

	@Transactional(readOnly = true)
	public DashboardSummaryResponse summary(CurrentUser user, Long storeId) {
		Scope scope = new Scope(ownersVisibleTo(user), storeId);
		YearMonth thisMonth = YearMonth.now(clock.withZone(BUSINESS_ZONE));
		YearMonth lastMonth = thisMonth.minusMonths(1);
		Instant revenueFrom = startOf(thisMonth.minusMonths(REVENUE_MONTHS - 1L));

		return new DashboardSummaryResponse(
				revenue(scope, thisMonth),
				revenueByMethod(scope, revenueFrom),
				queries.revenueByStore(scope, revenueFrom),
				queries.receivables(scope),
				queries.ordersAwaitingDelivery(scope),
				queries.refundsDue(scope),
				new NewCustomers(
						queries.newCustomers(scope, startOf(thisMonth), startOf(thisMonth.plusMonths(1))),
						queries.newCustomers(scope, startOf(lastMonth), startOf(thisMonth))),
				customersBySource(scope),
				customerFunnel(scope, revenueFrom, thisMonth),
				new OrderCycle(
						days(queries.avgDaysToConfirm(scope, revenueFrom)), queries.confirmedCount(scope, revenueFrom),
						days(queries.avgDaysToDeliver(scope, revenueFrom)), queries.deliveredCount(scope, revenueFrom)),
				queries.collection(scope, revenueFrom),
				new LowStock(LOW_STOCK_THRESHOLD, queries.lowStockCount(scope, LOW_STOCK_THRESHOLD),
						queries.lowStockItems(scope, LOW_STOCK_THRESHOLD, LOW_STOCK_ITEMS)),
				new Onboarding(queries.hasProducts(), queries.hasStock(), queries.hasOrders(scope)));
	}

	// Đủ 6 tháng liền nhau, cũ trước; tháng chưa thu đồng nào vẫn có mặt với số 0 để biểu đồ không bị hở
	private Revenue revenue(Scope scope, YearMonth thisMonth) {
		YearMonth first = thisMonth.minusMonths(REVENUE_MONTHS - 1L);
		Map<String, BigDecimal> amounts = queries.revenueByMonth(scope, startOf(first));
		List<MonthlyAmount> months = IntStream.range(0, REVENUE_MONTHS)
				.mapToObj(first::plusMonths)
				.map(month -> new MonthlyAmount(month.toString(), amounts.getOrDefault(month.toString(), BigDecimal.ZERO)))
				.toList();
		return new Revenue(months, months.get(REVENUE_MONTHS - 1).amount(), months.get(REVENUE_MONTHS - 2).amount());
	}

	// Đủ mọi hình thức theo thứ tự enum, kể cả hình thức chưa thu đồng nào: màu biểu đồ đi theo nhóm
	private List<MethodAmount> revenueByMethod(Scope scope, Instant from) {
		Map<String, BigDecimal> amounts = queries.revenueByMethod(scope, from);
		return Arrays.stream(PaymentMethod.values())
				.map(method -> new MethodAmount(method, amounts.getOrDefault(method.name(), BigDecimal.ZERO)))
				.toList();
	}

	private List<SourceCount> customersBySource(Scope scope) {
		Map<String, Long> counts = queries.customersBySource(scope);
		return Arrays.stream(CustomerSource.values())
				.map(source -> new SourceCount(source, counts.getOrDefault(source.name(), 0L)))
				.toList();
	}

	private CustomerFunnel customerFunnel(Scope scope, Instant from, YearMonth thisMonth) {
		Map<String, Long> cohort = queries.customerCohort(scope, from);
		long leads = cohort.getOrDefault(CustomerStatus.LEAD.name(), 0L);
		long customers = cohort.getOrDefault(CustomerStatus.CUSTOMER.name(), 0L);
		long inactive = cohort.getOrDefault(CustomerStatus.INACTIVE.name(), 0L);
		Instant thisStart = startOf(thisMonth);
		Instant nextStart = startOf(thisMonth.plusMonths(1));
		return new CustomerFunnel(leads + customers + inactive, leads, customers, inactive,
				queries.conversions(scope, thisStart, nextStart),
				queries.conversions(scope, startOf(thisMonth.minusMonths(1)), thisStart),
				days(queries.avgDaysToConvert(scope, from, nextStart)));
	}

	// Làm tròn 1 chữ số thập phân; null giữ nguyên (chưa có gì để đo, khác với 0 ngày)
	private static Double days(Double value) {
		return value == null ? null : Math.round(value * 10) / 10.0;
	}

	// null: xem tất cả
	private Set<Long> ownersVisibleTo(CurrentUser user) {
		if (user.is(Role.ADMIN)) {
			return null;
		}
		if (user.is(Role.MANAGER)) {
			return userService.getManagedMemberIds(user.id());
		}
		return Set.of(user.id());
	}

	private static Instant startOf(YearMonth month) {
		return month.atDay(1).atStartOfDay(BUSINESS_ZONE).toInstant();
	}

}
