package com.mocan.crm.order;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mocan.crm.auth.CurrentUser;
import com.mocan.crm.auth.Role;
import com.mocan.crm.auth.UserService;
import com.mocan.crm.common.error.BusinessException;
import com.mocan.crm.common.web.PageResponse;
import com.mocan.crm.customer.CustomerService;
import com.mocan.crm.customer.dto.CustomerResponse;
import com.mocan.crm.inventory.InventoryService;
import com.mocan.crm.inventory.StockSource;
import com.mocan.crm.inventory.WarehouseService;
import com.mocan.crm.order.dto.OrderLineRequest;
import com.mocan.crm.order.dto.OrderLineResponse;
import com.mocan.crm.order.dto.OrderRequest;
import com.mocan.crm.order.dto.OrderResponse;
import com.mocan.crm.order.dto.OrderSearchRequest;
import com.mocan.crm.order.dto.OrderSummaryResponse;
import com.mocan.crm.order.dto.PayableOrder;
import com.mocan.crm.product.ProductService;
import com.mocan.crm.product.dto.VariantSummary;
import com.mocan.crm.store.StoreService;

import lombok.RequiredArgsConstructor;

/**
 * Đơn bán lẻ: DRAFT → CONFIRMED (giữ hàng) → DELIVERED (xuất kho); hủy được khi chưa giao (trả hàng đang giữ).
 * Phạm vi dữ liệu như khách hàng: ADMIN thấy mọi đơn, MANAGER thấy đơn của nhóm mình, SALE thấy đơn mình phụ trách.
 * Đơn ngoài phạm vi trả 404 như không tồn tại. Đơn không bao giờ xóa.
 */
@Service
@RequiredArgsConstructor
public class OrderService {

	static final String ORDER_NOT_FOUND = "ORDER_NOT_FOUND";
	static final String ORDER_NOT_EDITABLE = "ORDER_NOT_EDITABLE";
	static final String ORDER_INVALID_STATUS = "ORDER_INVALID_STATUS";
	static final String INVALID_CUSTOMER = "INVALID_CUSTOMER";
	static final String INVALID_VARIANT = "INVALID_VARIANT";
	static final String INVALID_WAREHOUSE = "INVALID_WAREHOUSE";
	static final String INVALID_DISCOUNT = "INVALID_DISCOUNT";
	static final String DUPLICATE_ORDER_LINE = "DUPLICATE_ORDER_LINE";
	static final String STORE_REQUIRED = "STORE_REQUIRED";

	private static final String STOCK_SOURCE = "ORDER";
	private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
	// Giữ và xuất hàng theo cùng một thứ tự dòng tồn, để hai đơn chạy cùng lúc không khóa chéo nhau (deadlock)
	private static final Comparator<SalesOrderLine> STOCK_ORDER = Comparator
			.comparing(SalesOrderLine::getWarehouseId).thenComparing(SalesOrderLine::getVariantId);

	private final SalesOrderRepository orderRepository;
	private final OrderMapper orderMapper;
	private final CustomerService customerService;
	private final ProductService productService;
	private final WarehouseService warehouseService;
	private final InventoryService inventoryService;
	private final UserService userService;
	private final StoreService storeService;
	private final Clock clock;

	@Transactional(readOnly = true)
	public PageResponse<OrderSummaryResponse> search(OrderSearchRequest search, CurrentUser user) {
		Specification<SalesOrder> filter = Specification.allOf(Arrays.asList(
				visibleTo(user),
				equal("status", search.status()),
				equal("customerId", search.customerId()),
				equal("ownerId", search.ownerId()),
				equal("storeId", search.storeId())));
		Page<SalesOrder> page = orderRepository.findAll(filter,
				PageRequest.of(search.pageOrDefault(), search.sizeOrDefault(), NEWEST_FIRST));

		Map<Long, String> customers = customerService.getFullNames(
				page.getContent().stream().map(SalesOrder::getCustomerId).distinct().toList());
		Map<Long, String> owners = userService.getFullNames(
				page.getContent().stream().map(SalesOrder::getOwnerId).distinct().toList());
		Map<Long, String> stores = storeService.getNames(
				page.getContent().stream().map(SalesOrder::getStoreId).distinct().toList());
		return PageResponse.of(page, o -> orderMapper.toSummary(o, customers.get(o.getCustomerId()),
				owners.get(o.getOwnerId()), stores.get(o.getStoreId())));
	}

	@Transactional(readOnly = true)
	public OrderResponse get(Long id, CurrentUser user) {
		SalesOrder order = orderRepository.findById(id).filter(o -> isVisible(o, user))
				.orElseThrow(OrderService::notFound);
		return toResponse(order);
	}

	@Transactional
	public OrderResponse create(OrderRequest request, CurrentUser user) {
		SalesOrder order = new SalesOrder(user.id());
		fill(order, request, user);
		return toResponse(orderRepository.saveAndFlush(order));
	}

	// Sửa đơn nháp: thay toàn bộ dòng, chụp lại giá hiện tại
	@Transactional
	public OrderResponse update(Long id, OrderRequest request, CurrentUser user) {
		SalesOrder order = findVisibleLocked(id, user);
		if (order.getStatus() != OrderStatus.DRAFT) {
			throw new BusinessException(HttpStatus.CONFLICT, ORDER_NOT_EDITABLE,
					"Chỉ sửa được đơn nháp. Đơn đã xác nhận thì hủy rồi tạo đơn mới.");
		}
		order.clearLines();
		orderRepository.flush();
		fill(order, request, user);
		return toResponse(orderRepository.saveAndFlush(order));
	}

	// Giữ hàng cho mọi dòng; thiếu một dòng thì cả đơn không được xác nhận (transaction rollback các dòng đã giữ)
	@Transactional
	public OrderResponse confirm(Long id, CurrentUser user) {
		SalesOrder order = findVisibleLocked(id, user);
		requireStatus(order, OrderStatus.DRAFT, "Chỉ xác nhận được đơn nháp.");
		Map<Long, String> warehouses = warehouseNames(order);
		for (SalesOrderLine line : sortedForStock(order)) {
			try {
				inventoryService.reserve(line.getWarehouseId(), line.getVariantId(), line.getQuantity());
			} catch (BusinessException e) {
				if (!InventoryService.INVENTORY_INSUFFICIENT.equals(e.getCode())) {
					throw e;
				}
				throw new BusinessException(HttpStatus.CONFLICT, InventoryService.INVENTORY_INSUFFICIENT,
						"Không đủ hàng có thể bán cho " + line.getSku() + " (" + line.getVariantName() + ") tại "
								+ warehouses.get(line.getWarehouseId()) + ".");
			}
		}
		order.confirm(clock.instant());
		return toResponse(order);
	}

	@Transactional
	public OrderResponse deliver(Long id, CurrentUser user) {
		SalesOrder order = findVisibleLocked(id, user);
		requireStatus(order, OrderStatus.CONFIRMED, "Chỉ giao được đơn đã xác nhận.");
		StockSource source = new StockSource(STOCK_SOURCE, order.getId());
		for (SalesOrderLine line : sortedForStock(order)) {
			inventoryService.fulfillReservation(line.getWarehouseId(), line.getVariantId(), line.getQuantity(),
					source, user);
		}
		order.deliver(clock.instant());
		return toResponse(order);
	}

	@Transactional
	public OrderResponse cancel(Long id, String reason, CurrentUser user) {
		SalesOrder order = findVisibleLocked(id, user);
		if (order.getStatus() != OrderStatus.DRAFT && order.getStatus() != OrderStatus.CONFIRMED) {
			throw invalidStatus("Chỉ hủy được đơn chưa giao.");
		}
		if (order.getStatus() == OrderStatus.CONFIRMED) {
			for (SalesOrderLine line : sortedForStock(order)) {
				inventoryService.release(line.getWarehouseId(), line.getVariantId(), line.getQuantity());
			}
		}
		order.cancel(reason, clock.instant());
		return toResponse(order);
	}

	// ----- Dành cho module thanh toán -----

	// Đơn trong phạm vi người dùng; ngoài phạm vi báo ORDER_NOT_FOUND như các API đơn hàng
	@Transactional(readOnly = true)
	public PayableOrder getPayable(Long id, CurrentUser user) {
		return toPayable(orderRepository.findById(id).filter(o -> isVisible(o, user))
				.orElseThrow(OrderService::notFound));
	}

	// Khóa dòng đơn tới hết transaction của bên gọi, để hai phiếu thu cùng lúc không cùng vượt số còn lại
	// và đơn không đổi trạng thái giữa chừng
	@Transactional
	public PayableOrder lockPayable(Long id, CurrentUser user) {
		return toPayable(findVisibleLocked(id, user));
	}

	// ----- Nội bộ -----

	private static PayableOrder toPayable(SalesOrder order) {
		return new PayableOrder(order.getId(), SalesOrder.codeOf(order.getId()), order.getStatus(), order.getTotal());
	}

	// Khách, người phụ trách, chi nhánh, các dòng hàng và tiền; dùng chung cho tạo và sửa
	private void fill(SalesOrder order, OrderRequest request, CurrentUser user) {
		CustomerResponse customer = requireCustomer(request.customerId(), user);
		// Đơn thuộc về sale đang phụ trách khách; khách chưa chia thì thuộc người tạo đơn
		Long ownerId = customer.ownerId() != null ? customer.ownerId() : user.id();
		Long storeId = resolveStore(request.storeId(), order.getStoreId(), ownerId, user);
		order.updateHeader(customer.id(), ownerId, storeId, request.note());

		List<SalesOrderLine> lines = buildLines(request.lines());
		BigDecimal subtotal = lines.stream().map(SalesOrderLine::getLineTotal).reduce(BigDecimal.ZERO,
				BigDecimal::add);
		BigDecimal discount = orZero(request.discount());
		if (discount.compareTo(subtotal) > 0) {
			throw invalidDiscount("Giảm giá trên đơn lớn hơn tổng tiền hàng.");
		}
		order.addLines(lines, discount);
	}

	// Chi nhánh gửi lên; không gửi thì giữ chi nhánh cũ, đơn mới thì lấy theo nhóm của sale phụ trách rồi người tạo
	private Long resolveStore(Long requested, Long current, Long ownerId, CurrentUser user) {
		Long storeId = requested != null ? requested
				: current != null ? current
				: userService.findStoreIdOf(ownerId).or(() -> userService.findStoreIdOf(user.id()))
						.orElseThrow(() -> new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, STORE_REQUIRED,
								"Chọn chi nhánh bán cho đơn hàng."));
		storeService.checkAssignable(storeId, current);
		return storeId;
	}

	private List<SalesOrderLine> buildLines(List<OrderLineRequest> requests) {
		Set<String> seen = new HashSet<>();
		for (OrderLineRequest line : requests) {
			if (!seen.add(line.variantId() + ":" + line.warehouseId())) {
				throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, DUPLICATE_ORDER_LINE,
						"Một biến thể ở cùng một kho chỉ được nằm trên một dòng; hãy gộp số lượng.");
			}
		}
		Map<Long, VariantSummary> variants = productService.getVariantSummaries(
				requests.stream().map(OrderLineRequest::variantId).distinct().toList());
		requests.stream().map(OrderLineRequest::warehouseId).distinct().forEach(warehouseId -> {
			if (!warehouseService.isActive(warehouseId)) {
				throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, INVALID_WAREHOUSE,
						"Kho xuất hàng không tồn tại hoặc đã ngừng dùng.");
			}
		});

		return requests.stream().map(request -> {
			VariantSummary variant = variants.get(request.variantId());
			if (variant == null) {
				throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, INVALID_VARIANT,
						"Biến thể sản phẩm không tồn tại hoặc đã ngừng bán.");
			}
			BigDecimal discount = orZero(request.discount());
			if (discount.compareTo(SalesOrderLine.gross(variant.price(), request.quantity())) > 0) {
				throw invalidDiscount("Giảm giá của dòng " + variant.sku() + " lớn hơn thành tiền của dòng.");
			}
			return new SalesOrderLine(variant.variantId(), request.warehouseId(), variant.sku(),
					variant.productName(), variant.variantName(), variant.price(), request.quantity(), discount);
		}).toList();
	}

	// Khách phải nằm trong phạm vi người dùng được xem (SALE chỉ đặt cho khách mình phụ trách)
	private CustomerResponse requireCustomer(Long customerId, CurrentUser user) {
		try {
			return customerService.get(customerId, user);
		} catch (BusinessException e) {
			if (e.getStatus() != HttpStatus.NOT_FOUND) {
				throw e;
			}
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, INVALID_CUSTOMER,
					"Khách hàng không tồn tại hoặc không thuộc phạm vi của bạn.");
		}
	}

	private SalesOrder findVisibleLocked(Long id, CurrentUser user) {
		return orderRepository.findWithLockById(id).filter(o -> isVisible(o, user))
				.orElseThrow(OrderService::notFound);
	}

	private boolean isVisible(SalesOrder order, CurrentUser user) {
		return switch (user.role()) {
			case ADMIN -> true;
			case MANAGER -> userService.getManagedMemberIds(user.id()).contains(order.getOwnerId());
			case SALE -> order.getOwnerId().equals(user.id());
			// Controller đã chặn DESIGNER; chặn thêm ở đây phòng khi service được gọi từ nơi khác
			case DESIGNER -> false;
		};
	}

	private Specification<SalesOrder> visibleTo(CurrentUser user) {
		if (user.is(Role.ADMIN)) {
			return null;
		}
		if (user.is(Role.MANAGER)) {
			Set<Long> members = userService.getManagedMemberIds(user.id());
			return (root, query, cb) -> root.get("ownerId").in(members);
		}
		if (user.is(Role.SALE)) {
			return (root, query, cb) -> cb.equal(root.get("ownerId"), user.id());
		}
		return (root, query, cb) -> cb.disjunction();
	}

	private static List<SalesOrderLine> sortedForStock(SalesOrder order) {
		return order.getLines().stream().sorted(STOCK_ORDER).toList();
	}

	private Map<Long, String> warehouseNames(SalesOrder order) {
		return warehouseService.getNames(order.getLines().stream().map(SalesOrderLine::getWarehouseId).distinct()
				.toList());
	}

	private OrderResponse toResponse(SalesOrder order) {
		Map<Long, String> warehouses = warehouseNames(order);
		List<OrderLineResponse> lines = order.getLines().stream()
				.map(line -> orderMapper.toResponse(line, warehouses.get(line.getWarehouseId()))).toList();
		// Người phụ trách thường cũng là người tạo đơn nên bỏ trùng
		Map<Long, String> users = userService.getFullNames(
				Stream.of(order.getOwnerId(), order.getCreatedBy()).filter(Objects::nonNull).distinct().toList());
		String customerName = customerService.getFullNames(Set.of(order.getCustomerId()))
				.get(order.getCustomerId());
		String storeName = storeService.getNames(Set.of(order.getStoreId())).get(order.getStoreId());
		return orderMapper.toResponse(order, customerName, users.get(order.getOwnerId()), storeName,
				users.get(order.getCreatedBy()), lines);
	}

	private static void requireStatus(SalesOrder order, OrderStatus expected, String message) {
		if (order.getStatus() != expected) {
			throw invalidStatus(message);
		}
	}

	private static <T> Specification<T> equal(String attribute, Object value) {
		return value == null ? null : (root, query, cb) -> cb.equal(root.get(attribute), value);
	}

	private static BigDecimal orZero(BigDecimal value) {
		return value == null ? BigDecimal.ZERO : value;
	}

	private static BusinessException notFound() {
		return new BusinessException(HttpStatus.NOT_FOUND, ORDER_NOT_FOUND, "Không tìm thấy đơn hàng.");
	}

	private static BusinessException invalidStatus(String message) {
		return new BusinessException(HttpStatus.CONFLICT, ORDER_INVALID_STATUS, message);
	}

	private static BusinessException invalidDiscount(String message) {
		return new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, INVALID_DISCOUNT, message);
	}

}
