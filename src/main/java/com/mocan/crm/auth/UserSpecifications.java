package com.mocan.crm.auth;

import java.util.Collection;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

/**
 * Điều kiện lọc danh sách nhân viên. Điều kiện nào null thì bỏ qua.
 */
final class UserSpecifications {

	private UserSpecifications() {
	}

	static Specification<User> matchesKeyword(String keyword) {
		if (keyword == null || keyword.isBlank()) {
			return null;
		}
		String text = "%" + keyword.trim().toLowerCase(Locale.ROOT)
				.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
		return (root, query, cb) -> cb.or(
				cb.like(cb.lower(root.get("fullName")), text, '\\'),
				cb.like(root.get("email"), text, '\\'));
	}

	static Specification<User> hasRole(Role role) {
		return role == null ? null : (root, query, cb) -> cb.equal(root.get("role"), role);
	}

	static Specification<User> inTeam(Long teamId) {
		return teamId == null ? null : (root, query, cb) -> cb.equal(root.get("teamId"), teamId);
	}

	static Specification<User> isActive(Boolean active) {
		return active == null ? null : (root, query, cb) -> cb.equal(root.get("active"), active);
	}

	static Specification<User> idIn(Collection<Long> ids) {
		return (root, query, cb) -> root.get("id").in(ids);
	}

}
