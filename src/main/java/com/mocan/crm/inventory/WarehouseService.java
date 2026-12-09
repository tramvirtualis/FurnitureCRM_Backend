package com.mocan.crm.inventory;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mocan.crm.common.error.BusinessException;
import com.mocan.crm.common.web.PageResponse;
import com.mocan.crm.inventory.dto.WarehouseRequest;
import com.mocan.crm.inventory.dto.WarehouseResponse;
import com.mocan.crm.inventory.dto.WarehouseSearchRequest;
import com.mocan.crm.store.StoreService;

import lombok.RequiredArgsConstructor;

/**
 * Danh sách kho, showroom. Ai đăng nhập cũng xem được; chỉ ADMIN thêm, sửa, ngừng dùng (controller chặn).
 * Kho không xóa được, chỉ ngừng dùng khi đã hết hàng.
 */
@Service
@RequiredArgsConstructor
public class WarehouseService {

	static final String WAREHOUSE_NOT_FOUND = "WAREHOUSE_NOT_FOUND";
	static final String WAREHOUSE_CODE_EXISTS = "WAREHOUSE_CODE_EXISTS";
	static final String WAREHOUSE_NOT_EMPTY = "WAREHOUSE_NOT_EMPTY";
	static final String INVALID_WAREHOUSE = "INVALID_WAREHOUSE";
	static final String WAREHOUSE_INACTIVE = "WAREHOUSE_INACTIVE";

	private static final Sort BY_CODE = Sort.by(Sort.Order.asc("code"), Sort.Order.asc("id"));

	private final WarehouseRepository warehouseRepository;
	private final InventoryRepository inventoryRepository;
	private final InventoryMapper inventoryMapper;
	private final StoreService storeService;

	@Transactional(readOnly = true)
	public PageResponse<WarehouseResponse> search(WarehouseSearchRequest search) {
		Specification<Warehouse> filter = Specification.allOf(Arrays.asList(
				equal("active", search.active()),
				equal("storeId", search.storeId())));
		Page<Warehouse> page = warehouseRepository.findAll(filter,
				PageRequest.of(search.pageOrDefault(), search.sizeOrDefault(), BY_CODE));
		Map<Long, String> stores = storeService.getNames(
				page.getContent().stream().map(Warehouse::getStoreId).filter(Objects::nonNull).distinct().toList());
		// Kho tổng không có chi nhánh (Map.of() không nhận khóa null)
		return PageResponse.of(page, w -> inventoryMapper.toResponse(w,
				w.getStoreId() == null ? null : stores.get(w.getStoreId())));
	}

	@Transactional
	public WarehouseResponse create(WarehouseRequest request) {
		String code = normalizeCode(request.code());
		if (warehouseRepository.existsByCode(code)) {
			throw codeExists();
		}
		checkStore(request.storeId(), null);
		return toResponse(saveCheckingCode(new Warehouse(code, request.name(), request.address(), request.storeId())));
	}

	@Transactional
	public WarehouseResponse update(Long id, WarehouseRequest request) {
		Warehouse warehouse = findWarehouse(id);
		String code = normalizeCode(request.code());
		if (warehouseRepository.existsByCodeAndIdNot(code, id)) {
			throw codeExists();
		}
		checkStore(request.storeId(), warehouse.getStoreId());
		warehouse.updateDetails(code, request.name(), request.address(), request.storeId());
		return toResponse(saveCheckingCode(warehouse));
	}

	// Ngừng dùng kho còn hàng sẽ làm số hàng đó "biến mất" khỏi chỗ bán; phải chuyển kho hoặc xuất hết trước
	@Transactional
	public WarehouseResponse deactivate(Long id) {
		Warehouse warehouse = findWarehouse(id);
		if (inventoryRepository.existsByWarehouseIdAndOnHandGreaterThan(id, 0)) {
			throw new BusinessException(HttpStatus.CONFLICT, WAREHOUSE_NOT_EMPTY,
					"Kho còn hàng. Hãy chuyển hoặc xuất hết hàng trước khi ngừng dùng kho.");
		}
		warehouse.setActive(false);
		return toResponse(warehouse);
	}

	@Transactional
	public WarehouseResponse activate(Long id) {
		Warehouse warehouse = findWarehouse(id);
		warehouse.setActive(true);
		return toResponse(warehouse);
	}

	// Kho nhận phiếu nhập, xuất: phải có và đang dùng
	Warehouse requireActive(Long id) {
		Warehouse warehouse = warehouseRepository.findById(id)
				.orElseThrow(() -> new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, INVALID_WAREHOUSE,
						"Kho không tồn tại."));
		if (!warehouse.isActive()) {
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, WAREHOUSE_INACTIVE,
					"Kho " + warehouse.getName() + " đã ngừng dùng.");
		}
		return warehouse;
	}

	// ----- Dành cho module khác (đơn hàng) -----

	// Kho có và đang dùng
	@Transactional(readOnly = true)
	public boolean isActive(Long id) {
		return warehouseRepository.findById(id).map(Warehouse::isActive).orElse(false);
	}

	@Transactional(readOnly = true)
	public Map<Long, String> getNames(Collection<Long> ids) {
		return namesOf(ids);
	}

	Map<Long, String> namesOf(Collection<Long> ids) {
		if (ids.isEmpty()) {
			return Map.of();
		}
		return warehouseRepository.findAllById(ids).stream()
				.collect(Collectors.toMap(Warehouse::getId, Warehouse::getName));
	}

	// Kho tổng không cần chi nhánh
	private void checkStore(Long storeId, Long current) {
		if (storeId != null) {
			storeService.checkAssignable(storeId, current);
		}
	}

	private WarehouseResponse toResponse(Warehouse warehouse) {
		String storeName = warehouse.getStoreId() == null ? null
				: storeService.getNames(List.of(warehouse.getStoreId())).get(warehouse.getStoreId());
		return inventoryMapper.toResponse(warehouse, storeName);
	}

	private static <T> Specification<T> equal(String attribute, Object value) {
		return value == null ? null : (root, query, cb) -> cb.equal(root.get(attribute), value);
	}

	private Warehouse findWarehouse(Long id) {
		return warehouseRepository.findById(id).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
				WAREHOUSE_NOT_FOUND, "Không tìm thấy kho."));
	}

	// Ràng buộc unique trong DB là chốt cuối khi hai request dùng cùng mã một lúc
	private Warehouse saveCheckingCode(Warehouse warehouse) {
		try {
			return warehouseRepository.saveAndFlush(warehouse);
		} catch (DataIntegrityViolationException e) {
			throw codeExists();
		}
	}

	private static String normalizeCode(String raw) {
		return raw.trim().toUpperCase(Locale.ROOT);
	}

	private static BusinessException codeExists() {
		return new BusinessException(HttpStatus.CONFLICT, WAREHOUSE_CODE_EXISTS, "Đã có kho dùng mã này.");
	}

}
