package com.mocan.crm.customer;

import java.time.Clock;
import java.util.Arrays;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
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
import com.mocan.crm.customer.dto.CustomerRequest;
import com.mocan.crm.customer.dto.CustomerResponse;
import com.mocan.crm.customer.dto.CustomerSearchRequest;

import lombok.RequiredArgsConstructor;

/**
 * Quản lý khách hàng, có phạm vi dữ liệu theo vai trò:
 * ADMIN thấy mọi khách; MANAGER thấy khách của nhóm mình và khách chưa được chia; SALE chỉ thấy khách của mình.
 * Khách ngoài phạm vi trả 404 như không tồn tại, để không lộ thông tin.
 */
@Service
@RequiredArgsConstructor
public class CustomerService {

	static final String CUSTOMER_NOT_FOUND = "CUSTOMER_NOT_FOUND";
	static final String CUSTOMER_PHONE_EXISTS = "CUSTOMER_PHONE_EXISTS";
	static final String INVALID_PHONE = "INVALID_PHONE";
	static final String INVALID_OWNER = "INVALID_OWNER";
	static final String OWNER_CHANGE_NOT_ALLOWED = "OWNER_CHANGE_NOT_ALLOWED";

	private static final Set<Role> OWNER_ROLES = Set.of(Role.SALE, Role.MANAGER);
	private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

	private final CustomerRepository customerRepository;
	private final CustomerStatusChangeRepository statusChangeRepository;
	private final CustomerMapper customerMapper;
	private final UserService userService;
	private final Clock clock;

	@Transactional(readOnly = true)
	public PageResponse<CustomerResponse> search(CustomerSearchRequest search, CurrentUser user) {
		Specification<Customer> filter = Specification.allOf(Arrays.asList(
				visibleTo(user),
				CustomerSpecifications.matchesKeyword(search.q()),
				CustomerSpecifications.hasSource(search.source()),
				CustomerSpecifications.hasStatus(search.status()),
				CustomerSpecifications.ownedBy(search.ownerId())));
		Page<Customer> page = customerRepository.findAll(filter,
				PageRequest.of(search.pageOrDefault(), search.sizeOrDefault(), NEWEST_FIRST));

		Map<Long, String> ownerNames = userService.getFullNames(
				page.getContent().stream().map(Customer::getOwnerId).filter(Objects::nonNull).distinct().toList());
		return PageResponse.of(page, c -> customerMapper.toResponse(c,
				c.getOwnerId() == null ? null : ownerNames.get(c.getOwnerId())));
	}

	@Transactional(readOnly = true)
	public CustomerResponse get(Long id, CurrentUser user) {
		return toResponse(findVisible(id, user));
	}

	@Transactional
	public CustomerResponse create(CustomerRequest request, CurrentUser user) {
		String phone = normalizePhone(request.phone());
		if (customerRepository.existsByPhone(phone)) {
			throw phoneExists();
		}
		if (user.is(Role.SALE) && request.ownerId() != null && !request.ownerId().equals(user.id())) {
			throw ownerChangeNotAllowed();
		}
		Long ownerId = user.is(Role.SALE) ? user.id() : checkedOwner(request.ownerId(), user);
		CustomerStatus status = request.status() == null ? CustomerStatus.LEAD : request.status();
		Customer customer = new Customer(request.fullName(), phone, request.email(), request.address(),
				request.source(), status, ownerId);
		Customer saved = saveCheckingPhone(customer);
		recordStatus(saved.getId(), null, status, user);
		return toResponse(saved);
	}

	@Transactional
	public CustomerResponse update(Long id, CustomerRequest request, CurrentUser user) {
		Customer customer = findVisible(id, user);
		String phone = normalizePhone(request.phone());
		if (customerRepository.existsByPhoneAndIdNot(phone, id)) {
			throw phoneExists();
		}
		CustomerStatus previous = customer.getStatus();
		CustomerStatus status = request.status() == null ? previous : request.status();
		customer.updateDetails(request.fullName(), phone, request.email(), request.address(), request.source(),
				status);

		if (user.is(Role.SALE)) {
			// SALE gửi ownerId rỗng hoặc chính người đang phụ trách thì giữ nguyên; khác đi là định đổi người
			if (request.ownerId() != null && !request.ownerId().equals(customer.getOwnerId())) {
				throw ownerChangeNotAllowed();
			}
		} else if (!Objects.equals(request.ownerId(), customer.getOwnerId())) {
			customer.assignOwner(checkedOwner(request.ownerId(), user));
		}
		Customer saved = saveCheckingPhone(customer);
		if (status != previous) {
			recordStatus(saved.getId(), previous, status, user);
		}
		return toResponse(saved);
	}

	// Xóa mềm: khách vẫn còn trong DB (lịch sử đơn, dự án) nhưng không hiện ở đâu nữa
	@Transactional
	public void delete(Long id, CurrentUser user) {
		findVisible(id, user).softDelete(clock.instant());
	}

	// Lịch sử trạng thái để đo chuyển đổi; cùng transaction nên request lỗi thì không ghi
	private void recordStatus(Long customerId, CustomerStatus from, CustomerStatus to, CurrentUser user) {
		statusChangeRepository.save(new CustomerStatusChange(customerId, from, to, user.id(), clock.instant()));
	}

	private Customer findVisible(Long id, CurrentUser user) {
		return customerRepository.findOne(Specification.allOf(Arrays.asList(
				(root, query, cb) -> cb.equal(root.get("id"), id),
				visibleTo(user))))
				.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, CUSTOMER_NOT_FOUND,
						"Không tìm thấy khách hàng."));
	}

	private Specification<Customer> visibleTo(CurrentUser user) {
		return switch (user.role()) {
			case ADMIN -> null;
			case MANAGER -> CustomerSpecifications.ownedByAnyOrUnassigned(userService.getManagedMemberIds(user.id()));
			case SALE -> CustomerSpecifications.ownedBy(user.id());
			// Controller đã chặn DESIGNER; chặn thêm ở đây phòng khi service được gọi từ nơi khác
			case DESIGNER -> (root, query, cb) -> cb.disjunction();
		};
	}

	// ADMIN chọn sale bất kỳ đang hoạt động; MANAGER chỉ chọn người trong nhóm mình; null là chưa chia
	private Long checkedOwner(Long ownerId, CurrentUser user) {
		if (ownerId == null) {
			return null;
		}
		boolean validOwner = userService.isActiveWithRole(ownerId, OWNER_ROLES)
				&& (!user.is(Role.MANAGER) || userService.getManagedMemberIds(user.id()).contains(ownerId));
		if (!validOwner) {
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, INVALID_OWNER,
					"Người phụ trách không hợp lệ hoặc không thuộc nhóm của bạn.");
		}
		return ownerId;
	}

	// Ràng buộc unique trong DB là chốt cuối khi hai request tạo cùng số điện thoại một lúc
	private Customer saveCheckingPhone(Customer customer) {
		try {
			return customerRepository.saveAndFlush(customer);
		} catch (DataIntegrityViolationException e) {
			throw phoneExists();
		}
	}

	// Tên khách theo id, lấy một lần cho cả trang dữ liệu của module khác (đơn hàng); khách đã xóa không có trong kết quả
	@Transactional(readOnly = true)
	public Map<Long, String> getFullNames(Collection<Long> ids) {
		if (ids.isEmpty()) {
			return Map.of();
		}
		return customerRepository.findAllById(ids).stream()
				.collect(Collectors.toMap(Customer::getId, Customer::getFullName));
	}

	private CustomerResponse toResponse(Customer customer) {
		String ownerName = customer.getOwnerId() == null ? null
				: userService.getFullNames(Set.of(customer.getOwnerId())).get(customer.getOwnerId());
		return customerMapper.toResponse(customer, ownerName);
	}

	private static String normalizePhone(String raw) {
		return PhoneNumbers.normalize(raw).orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST,
				INVALID_PHONE, "Số điện thoại không hợp lệ (cần số di động Việt Nam 10 số)."));
	}

	private static BusinessException phoneExists() {
		return new BusinessException(HttpStatus.CONFLICT, CUSTOMER_PHONE_EXISTS,
				"Đã có khách hàng dùng số điện thoại này.");
	}

	private static BusinessException ownerChangeNotAllowed() {
		return new BusinessException(HttpStatus.FORBIDDEN, OWNER_CHANGE_NOT_ALLOWED,
				"Bạn không được đổi người phụ trách khách hàng.");
	}

}
