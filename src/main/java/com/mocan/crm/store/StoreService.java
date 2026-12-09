package com.mocan.crm.store;

import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mocan.crm.common.error.BusinessException;
import com.mocan.crm.common.web.PageResponse;
import com.mocan.crm.store.dto.StoreRequest;
import com.mocan.crm.store.dto.StoreResponse;
import com.mocan.crm.store.dto.StoreSearchRequest;

import lombok.RequiredArgsConstructor;

/**
 * Danh sách chi nhánh. Ai đăng nhập cũng xem được; chỉ ADMIN thêm, sửa, ngừng hoạt động (controller chặn).
 * Chi nhánh không xóa được; ngừng hoạt động thì không gắn được cho kho, nhóm, đơn, dự án mới nữa.
 */
@Service
@RequiredArgsConstructor
public class StoreService {

	static final String STORE_NOT_FOUND = "STORE_NOT_FOUND";
	static final String STORE_CODE_EXISTS = "STORE_CODE_EXISTS";
	static final String INVALID_STORE = "INVALID_STORE";

	private static final Sort BY_NAME = Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));

	private final StoreRepository storeRepository;
	private final StoreMapper storeMapper;

	@Transactional(readOnly = true)
	public PageResponse<StoreResponse> search(StoreSearchRequest search) {
		Specification<Store> filter = search.active() == null ? null
				: (root, query, cb) -> cb.equal(root.get("active"), search.active());
		return PageResponse.of(
				storeRepository.findAll(filter, PageRequest.of(search.pageOrDefault(), search.sizeOrDefault(), BY_NAME)),
				storeMapper::toResponse);
	}

	@Transactional(readOnly = true)
	public StoreResponse get(Long id) {
		return storeMapper.toResponse(findStore(id));
	}

	@Transactional
	public StoreResponse create(StoreRequest request) {
		String code = normalizeCode(request.code());
		if (storeRepository.existsByCode(code)) {
			throw codeExists();
		}
		return storeMapper.toResponse(saveCheckingCode(new Store(code, request.name(), request.address(),
				request.phone(), request.openingHours())));
	}

	@Transactional
	public StoreResponse update(Long id, StoreRequest request) {
		Store store = findStore(id);
		String code = normalizeCode(request.code());
		if (storeRepository.existsByCodeAndIdNot(code, id)) {
			throw codeExists();
		}
		store.updateDetails(code, request.name(), request.address(), request.phone(), request.openingHours());
		return storeMapper.toResponse(saveCheckingCode(store));
	}

	// Kho, nhóm, đơn, dự án đang gắn giữ nguyên; chỉ không gắn mới được nữa
	@Transactional
	public StoreResponse setActive(Long id, boolean active) {
		Store store = findStore(id);
		store.setActive(active);
		return storeMapper.toResponse(store);
	}

	// ----- Dành cho module khác (nhóm, kho, đơn hàng, dự án) -----

	/**
	 * Chi nhánh gắn cho bản ghi phải có và đang hoạt động. Giữ nguyên chi nhánh cũ ({@code current}) thì cho qua
	 * dù chi nhánh đó đã ngừng, để sửa thông tin khác của bản ghi cũ không bị chặn.
	 */
	@Transactional(readOnly = true)
	public void checkAssignable(Long storeId, Long current) {
		if (Objects.equals(storeId, current)) {
			return;
		}
		if (!storeRepository.findById(storeId).map(Store::isActive).orElse(false)) {
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, INVALID_STORE,
					"Chi nhánh không tồn tại hoặc đã ngừng hoạt động.");
		}
	}

	@Transactional(readOnly = true)
	public Map<Long, String> getNames(Collection<Long> ids) {
		if (ids.isEmpty()) {
			return Map.of();
		}
		return storeRepository.findAllById(ids).stream().collect(Collectors.toMap(Store::getId, Store::getName));
	}

	// ----- Nội bộ -----

	private Store findStore(Long id) {
		return storeRepository.findById(id).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
				STORE_NOT_FOUND, "Không tìm thấy chi nhánh."));
	}

	// Ràng buộc unique trong DB là chốt cuối khi hai request dùng cùng mã một lúc
	private Store saveCheckingCode(Store store) {
		try {
			return storeRepository.saveAndFlush(store);
		} catch (DataIntegrityViolationException e) {
			throw codeExists();
		}
	}

	private static String normalizeCode(String raw) {
		return raw.trim().toUpperCase(Locale.ROOT);
	}

	private static BusinessException codeExists() {
		return new BusinessException(HttpStatus.CONFLICT, STORE_CODE_EXISTS, "Đã có chi nhánh dùng mã này.");
	}

}
