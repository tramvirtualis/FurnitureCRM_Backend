package com.mocan.crm.customer;

import java.util.Collection;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

/**
 * Điều kiện lọc danh sách khách. Điều kiện nào null thì bỏ qua.
 */
final class CustomerSpecifications {

	private CustomerSpecifications() {
	}

	// Tìm theo tên, email (không phân biệt hoa thường) hoặc một phần số điện thoại.
	// Tạm dùng LIKE; tìm kiếm có dấu / không dấu, gõ sai sẽ chuyển sang OpenSearch.
	static Specification<Customer> matchesKeyword(String keyword) {
		if (keyword == null || keyword.isBlank()) {
			return null;
		}
		String text = "%" + escapeLike(keyword.trim().toLowerCase(Locale.ROOT)) + "%";
		String digits = keyword.replaceAll("\\D", "");
		return (root, query, cb) -> {
			var byName = cb.like(cb.lower(root.get("fullName")), text, '\\');
			var byEmail = cb.like(cb.lower(root.get("email")), text, '\\');
			if (digits.length() < 3) {
				return cb.or(byName, byEmail);
			}
			return cb.or(byName, byEmail, cb.like(root.get("phone"), "%" + digits + "%"));
		};
	}

	static Specification<Customer> hasSource(CustomerSource source) {
		return source == null ? null : (root, query, cb) -> cb.equal(root.get("source"), source);
	}

	static Specification<Customer> hasStatus(CustomerStatus status) {
		return status == null ? null : (root, query, cb) -> cb.equal(root.get("status"), status);
	}

	static Specification<Customer> ownedBy(Long ownerId) {
		return ownerId == null ? null : (root, query, cb) -> cb.equal(root.get("ownerId"), ownerId);
	}

	// Khách của các sale trong nhóm, hoặc khách chưa có ai phụ trách
	static Specification<Customer> ownedByAnyOrUnassigned(Collection<Long> ownerIds) {
		return (root, query, cb) -> cb.or(root.get("ownerId").in(ownerIds), cb.isNull(root.get("ownerId")));
	}

	private static String escapeLike(String value) {
		return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

}
