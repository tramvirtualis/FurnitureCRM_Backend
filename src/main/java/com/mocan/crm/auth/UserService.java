package com.mocan.crm.auth;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mocan.crm.auth.dto.UserResponse;
import com.mocan.crm.common.error.BusinessException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserService {

	private final UserRepository userRepository;
	private final TeamRepository teamRepository;
	private final UserMapper userMapper;
	private final PasswordEncoder passwordEncoder;

	@Transactional(readOnly = true)
	public UserResponse getProfile(Long userId) {
		return userRepository.findById(userId)
				.map(user -> userMapper.toResponse(user, user.getTeamId() == null ? null
						: teamRepository.findById(user.getTeamId()).map(Team::getName).orElse(null)))
				.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND",
						"Không tìm thấy người dùng."));
	}

	// Tên đầy đủ theo id, lấy một lần cho cả trang dữ liệu (tránh N+1)
	@Transactional(readOnly = true)
	public Map<Long, String> getFullNames(Collection<Long> userIds) {
		if (userIds.isEmpty()) {
			return Map.of();
		}
		return userRepository.findAllById(userIds).stream()
				.collect(Collectors.toMap(User::getId, User::getFullName));
	}

	// Id thành viên các nhóm do người này quản lý, gồm cả chính người đó
	@Transactional(readOnly = true)
	public Set<Long> getManagedMemberIds(Long managerId) {
		Set<Long> ids = new HashSet<>(userRepository.findMemberIdsOfTeamsManagedBy(managerId));
		ids.add(managerId);
		return ids;
	}

	/**
	 * Chi nhánh người dùng đang làm việc: chi nhánh của nhóm họ thuộc về; trưởng nhóm không thuộc nhóm nào thì lấy
	 * chi nhánh của nhóm đầu tiên họ quản lý. Rỗng khi người dùng không gắn với nhóm nào (ví dụ ADMIN).
	 */
	@Transactional(readOnly = true)
	public Optional<Long> findStoreIdOf(Long userId) {
		Optional<Long> ownTeam = userRepository.findById(userId).map(User::getTeamId)
				.flatMap(teamRepository::findById).map(Team::getStoreId);
		return ownTeam.isPresent() ? ownTeam
				: teamRepository.findFirstByManagerIdOrderByIdAsc(userId).map(Team::getStoreId);
	}

	// Người dùng tồn tại, đang hoạt động và có một trong các vai trò cho trước
	@Transactional(readOnly = true)
	public boolean isActiveWithRole(Long userId, Set<Role> roles) {
		return userRepository.findById(userId)
				.filter(User::isActive)
				.filter(user -> roles.contains(user.getRole()))
				.isPresent();
	}

	/**
	 * Tạo tài khoản ADMIN đầu tiên khi hệ thống chưa có người dùng nào.
	 *
	 * @return true nếu đã tạo, false nếu đã có người dùng từ trước
	 */
	@Transactional
	public boolean createInitialAdminIfNoUsers(String email, String rawPassword, String fullName) {
		if (userRepository.count() > 0) {
			return false;
		}
		userRepository.save(new User(email, passwordEncoder.encode(rawPassword), fullName, Role.ADMIN));
		return true;
	}

}
