package com.mocan.crm.inventory;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mocan.crm.auth.CurrentUser;
import com.mocan.crm.auth.UserService;
import com.mocan.crm.common.error.BusinessException;
import com.mocan.crm.common.web.PageResponse;
import com.mocan.crm.inventory.dto.InventoryResponse;
import com.mocan.crm.inventory.dto.InventorySearchRequest;
import com.mocan.crm.inventory.dto.ReverseMovementRequest;
import com.mocan.crm.inventory.dto.StockAdjustmentRequest;
import com.mocan.crm.inventory.dto.StockMovementRequest;
import com.mocan.crm.inventory.dto.StockMovementResponse;
import com.mocan.crm.inventory.dto.StockMovementSearchRequest;
import com.mocan.crm.inventory.dto.StockTransferRequest;
import com.mocan.crm.product.ProductService;
import com.mocan.crm.product.dto.VariantSummary;

import lombok.RequiredArgsConstructor;

/**
 * Tồn kho theo kho và thẻ kho.
 * <ul>
 * <li>Mọi thay đổi số đang có (on_hand) đều ghi một dòng thẻ kho trong cùng transaction.</li>
 * <li>Số lượng đổi qua {@link InventoryLedger} bằng câu SQL có điều kiện, không đọc rồi ghi.</li>
 * <li>Hàng đã giữ cho đơn (reserved) không xuất, chuyển hay kiểm kê xuống dưới được.</li>
 * </ul>
 * {@link #reserve} và {@link #release} dành cho module đơn hàng; không có endpoint riêng.
 */
@Service
@RequiredArgsConstructor
public class InventoryService {

	public static final String INVENTORY_INSUFFICIENT = "INVENTORY_INSUFFICIENT";
	static final String INVALID_ADJUSTMENT = "INVALID_ADJUSTMENT";
	static final String INVENTORY_NO_CHANGE = "INVENTORY_NO_CHANGE";
	static final String RESERVATION_MISMATCH = "INVENTORY_RESERVATION_MISMATCH";
	static final String INVALID_VARIANT = "INVALID_VARIANT";
	static final String SAME_WAREHOUSE = "SAME_WAREHOUSE";
	static final String MOVEMENT_NOT_FOUND = "MOVEMENT_NOT_FOUND";
	static final String MOVEMENT_NOT_REVERSIBLE = "MOVEMENT_NOT_REVERSIBLE";
	static final String MOVEMENT_ALREADY_REVERSED = "MOVEMENT_ALREADY_REVERSED";
	static final String ALREADY_FULFILLED = "STOCK_ALREADY_FULFILLED";

	private static final Sort INVENTORY_ORDER = Sort.by(Sort.Order.asc("variantId"), Sort.Order.asc("warehouseId"));
	private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

	private final InventoryLedger ledger;
	private final InventoryRepository inventoryRepository;
	private final StockMovementRepository movementRepository;
	private final WarehouseService warehouseService;
	private final InventoryMapper inventoryMapper;
	private final ProductService productService;
	private final UserService userService;
	private final Clock clock;

	// ----- Xem tồn và thẻ kho -----

	@Transactional(readOnly = true)
	public PageResponse<InventoryResponse> search(InventorySearchRequest search) {
		PageRequest pageable = PageRequest.of(search.pageOrDefault(), search.sizeOrDefault(), INVENTORY_ORDER);
		List<Specification<Inventory>> filters = new ArrayList<>(Arrays.asList(
				equal("warehouseId", search.warehouseId()),
				equal("variantId", search.variantId())));
		if (search.q() != null && !search.q().isBlank()) {
			List<Long> variantIds = productService.findVariantIds(search.q());
			if (variantIds.isEmpty()) {
				return new PageResponse<>(List.of(), pageable.getPageNumber(), pageable.getPageSize(), 0, 0);
			}
			filters.add((root, query, cb) -> root.get("variantId").in(variantIds));
		}
		Page<Inventory> page = inventoryRepository.findAll(Specification.allOf(filters), pageable);

		Map<Long, String> warehouses = warehouseService.namesOf(
				page.getContent().stream().map(Inventory::getWarehouseId).distinct().toList());
		Map<Long, VariantSummary> variants = productService.getVariantSummaries(
				page.getContent().stream().map(Inventory::getVariantId).distinct().toList());
		return PageResponse.of(page, i -> inventoryMapper.toResponse(i, warehouses.get(i.getWarehouseId()),
				variants.get(i.getVariantId())));
	}

	@Transactional(readOnly = true)
	public PageResponse<StockMovementResponse> searchMovements(StockMovementSearchRequest search) {
		Page<StockMovement> page = movementRepository.findAll(
				Specification.allOf(Arrays.asList(
						equal("warehouseId", search.warehouseId()),
						equal("variantId", search.variantId()))),
				PageRequest.of(search.pageOrDefault(), search.sizeOrDefault(), NEWEST_FIRST));
		return PageResponse.of(page, toMovementResponses(page.getContent())::get);
	}

	@Transactional(readOnly = true)
	public StockMovementResponse getMovement(Long id) {
		StockMovement movement = findMovement(id);
		return toMovementResponses(List.of(movement)).get(movement);
	}

	// ----- Phiếu kho -----

	@Transactional
	public StockMovementResponse receive(StockMovementRequest request, CurrentUser user) {
		warehouseService.requireActive(request.warehouseId());
		requireActiveVariant(request.variantId());
		int onHand = ledger.increase(request.warehouseId(), request.variantId(), request.quantity());
		return record(request.warehouseId(), request.variantId(), StockMovementType.RECEIPT, request.quantity(),
				onHand, request.note(), null, null, user);
	}

	@Transactional
	public StockMovementResponse issue(StockMovementRequest request, CurrentUser user) {
		warehouseService.requireActive(request.warehouseId());
		int onHand = take(request.warehouseId(), request.variantId(), request.quantity());
		return record(request.warehouseId(), request.variantId(), StockMovementType.ISSUE, -request.quantity(),
				onHand, request.note(), null, null, user);
	}

	@Transactional
	public StockMovementResponse adjust(StockAdjustmentRequest request, CurrentUser user) {
		long warehouseId = request.warehouseId();
		long variantId = request.variantId();
		warehouseService.requireActive(warehouseId);
		// Kiểm kê thấy hàng ở kho chưa từng có dòng tồn thì biến thể phải còn bán
		if (!inventoryRepository.existsByWarehouseIdAndVariantId(warehouseId, variantId)) {
			requireActiveVariant(variantId);
		}
		InventoryLedger.Level level = ledger.lock(warehouseId, variantId);
		int counted = request.countedQuantity();
		if (counted == level.onHand()) {
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, INVENTORY_NO_CHANGE,
					"Số đếm được bằng số trên hệ thống, không cần điều chỉnh.");
		}
		if (counted < level.reserved()) {
			throw new BusinessException(HttpStatus.CONFLICT, INVALID_ADJUSTMENT,
					"Đang có " + level.reserved() + " chiếc giữ cho đơn chưa giao; số kiểm kê không được thấp hơn.");
		}
		int onHand = ledger.setOnHand(warehouseId, variantId, counted);
		return record(warehouseId, variantId, StockMovementType.ADJUSTMENT, counted - level.onHand(), onHand,
				request.note(), null, null, user);
	}

	// Trả về phiếu xuất ở kho đi rồi phiếu nhập ở kho đến
	@Transactional
	public List<StockMovementResponse> transfer(StockTransferRequest request, CurrentUser user) {
		long from = request.fromWarehouseId();
		long to = request.toWarehouseId();
		long variantId = request.variantId();
		if (from == to) {
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, SAME_WAREHOUSE,
					"Kho đi và kho đến phải khác nhau.");
		}
		warehouseService.requireActive(from);
		warehouseService.requireActive(to);
		requireActiveVariant(variantId);

		// Khóa hai dòng theo thứ tự id kho, để hai lần chuyển ngược chiều nhau không khóa chéo (deadlock)
		ledger.lock(Math.min(from, to), variantId);
		ledger.lock(Math.max(from, to), variantId);
		int fromOnHand = take(from, variantId, request.quantity());
		int toOnHand = ledger.increase(to, variantId, request.quantity());
		return List.of(
				record(from, variantId, StockMovementType.TRANSFER_OUT, -request.quantity(), fromOnHand,
						request.note(), null, null, user),
				record(to, variantId, StockMovementType.TRANSFER_IN, request.quantity(), toOnHand, request.note(),
						null, null, user));
	}

	@Transactional
	public StockMovementResponse reverse(Long movementId, ReverseMovementRequest request, CurrentUser user) {
		StockMovement original = findMovement(movementId);
		if (!original.getType().isReversible()) {
			throw new BusinessException(HttpStatus.CONFLICT, MOVEMENT_NOT_REVERSIBLE,
					"Không đảo được phiếu chuyển kho hoặc phiếu đảo. Chuyển kho nhầm thì chuyển ngược lại.");
		}
		if (movementRepository.existsByReversalOfId(movementId)) {
			throw alreadyReversed();
		}
		long warehouseId = original.getWarehouseId();
		long variantId = original.getVariantId();
		warehouseService.requireActive(warehouseId);

		int change = -original.getQuantity();
		int onHand = change > 0 ? ledger.increase(warehouseId, variantId, change)
				: take(warehouseId, variantId, -change);
		try {
			return record(warehouseId, variantId, StockMovementType.REVERSAL, change, onHand,
					request == null ? null : request.note(), movementId, null, user);
		} catch (DataIntegrityViolationException e) {
			// Hai request cùng đảo một phiếu: unique reversal_of_id chặn bên thứ hai, transaction rollback cả số tồn
			throw alreadyReversed();
		}
	}

	// ----- Giữ hàng cho đơn (module đơn hàng gọi) -----

	@Transactional
	public void reserve(long warehouseId, long variantId, int quantity) {
		if (!ledger.reserve(warehouseId, variantId, quantity)) {
			throw insufficient();
		}
	}

	@Transactional
	public void release(long warehouseId, long variantId, int quantity) {
		if (!ledger.release(warehouseId, variantId, quantity)) {
			throw new BusinessException(HttpStatus.CONFLICT, RESERVATION_MISMATCH,
					"Số trả lại nhiều hơn số đang giữ cho đơn.");
		}
	}

	// Giao hàng đã giữ: trừ cả số đang có lẫn số đang giữ, ghi phiếu SALE gắn với chứng từ nguồn
	@Transactional
	public void fulfillReservation(long warehouseId, long variantId, int quantity, StockSource source,
			CurrentUser user) {
		int onHand = ledger.consumeReserved(warehouseId, variantId, quantity)
				.orElseThrow(() -> new BusinessException(HttpStatus.CONFLICT, RESERVATION_MISMATCH,
						"Số giao nhiều hơn số đang giữ cho đơn."));
		try {
			record(warehouseId, variantId, StockMovementType.SALE, -quantity, onHand, null, null, source, user);
		} catch (DataIntegrityViolationException e) {
			// Unique theo nguồn: chứng từ này đã xuất kho rồi, transaction rollback cả phần trừ tồn ở trên
			throw new BusinessException(HttpStatus.CONFLICT, ALREADY_FULFILLED, "Chứng từ này đã được xuất kho.");
		}
	}

	// ----- Nội bộ -----

	private int take(long warehouseId, long variantId, int quantity) {
		return ledger.decrease(warehouseId, variantId, quantity).orElseThrow(InventoryService::insufficient);
	}

	private void requireActiveVariant(long variantId) {
		if (!productService.isActiveVariant(variantId)) {
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, INVALID_VARIANT,
					"Biến thể sản phẩm không tồn tại hoặc đã ngừng bán.");
		}
	}

	private StockMovementResponse record(long warehouseId, long variantId, StockMovementType type, int quantity,
			int onHandAfter, String note, Long reversalOfId, StockSource source, CurrentUser user) {
		StockMovement movement = movementRepository.saveAndFlush(new StockMovement(warehouseId, variantId, type,
				quantity, onHandAfter, note, reversalOfId, source, user.id(), clock.instant()));
		return toMovementResponses(List.of(movement)).get(movement);
	}

	private StockMovement findMovement(Long id) {
		return movementRepository.findById(id).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
				MOVEMENT_NOT_FOUND, "Không tìm thấy phiếu kho."));
	}

	// Nạp tên kho, biến thể, người tạo theo lô cho cả danh sách, tránh N+1
	private Map<StockMovement, StockMovementResponse> toMovementResponses(List<StockMovement> movements) {
		Map<Long, String> warehouses = warehouseService.namesOf(
				movements.stream().map(StockMovement::getWarehouseId).distinct().toList());
		Map<Long, VariantSummary> variants = productService.getVariantSummaries(
				movements.stream().map(StockMovement::getVariantId).distinct().toList());
		Map<Long, String> users = userService.getFullNames(
				movements.stream().map(StockMovement::getCreatedBy).filter(Objects::nonNull).distinct().toList());
		Map<StockMovement, StockMovementResponse> result = new IdentityHashMap<>();
		for (StockMovement m : movements) {
			result.put(m, inventoryMapper.toResponse(m, warehouses.get(m.getWarehouseId()),
					variants.get(m.getVariantId()), users.get(m.getCreatedBy())));
		}
		return result;
	}

	private static <T> Specification<T> equal(String attribute, Long value) {
		return value == null ? null : (root, query, cb) -> cb.equal(root.get(attribute), value);
	}

	private static BusinessException insufficient() {
		return new BusinessException(HttpStatus.CONFLICT, INVENTORY_INSUFFICIENT,
				"Không đủ hàng có thể bán trong kho (đã trừ hàng giữ cho đơn).");
	}

	private static BusinessException alreadyReversed() {
		return new BusinessException(HttpStatus.CONFLICT, MOVEMENT_ALREADY_REVERSED, "Phiếu này đã được đảo.");
	}

}
