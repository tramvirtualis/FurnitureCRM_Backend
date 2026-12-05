package com.mocan.crm.auth;

import java.time.Clock;
import java.util.Arrays;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mocan.crm.auth.dto.CreateUserRequest;
import com.mocan.crm.auth.dto.ResetPasswordRequest;
import com.mocan.crm.auth.dto.UpdateUserRequest;
import com.mocan.crm.auth.dto.UserResponse;
import com.mocan.crm.auth.dto.UserSearchRequest;
import com.mocan.crm.common.error.BusinessException;
import com.mocan.crm.common.web.PageResponse;

import lombok.RequiredArgsConstructor;

/**
 * Quản lý tài khoản nhân viên. ADMIN thấy và sửa mọi tài khoản;
 * MANAGER chỉ xem được thành viên các nhóm mình quản lý (để chia khách), người ngoài nhóm trả 404.
 */
@Service
@RequiredArgsConstructor
class UserManagementService {

	static final String USER_NOT_FOUND = "USER_NOT_FOUND";
	static final String EMAIL_EXISTS = "EMAIL_EXISTS";
	static final String INVALID_TEAM = "INVALID_TEAM";
	static final String CANNOT_DEACTIVATE_SELF = "CANNOT_DEACTIVATE_SELF";
	static final String LAST_ADMIN = "LAST_ADMIN";

	private static final Sort BY_NAME = Sort.by("fullName", "id");

	private final UserRepository userRepository;
	private final TeamRepository teamRepository;
	private final RefreshTokenRepository refreshTokenRepository;
	private final UserService userService;
	private final UserMapper userMapper;
	private final PasswordEncoder passwordEncoder;
	private final Clock clock;

	@Transactional(readOnly = true)
	public PageResponse<UserResponse> search(UserSearchRequest search, CurrentUser currentUser) {
		Specification<User> filter = Specification.allOf(Arrays.asList(
				visibleTo(currentUser),
				UserSpecifications.matchesKeyword(search.q()),
				UserSpecifications.hasRole(search.role()),
				UserSpecifications.inTeam(search.teamId()),
				UserSpecifications.isActive(search.active())));
		Page<User> page = userRepository.findAll(filter,
				PageRequest.of(search.pageOrDefault(), search.sizeOrDefault(), BY_NAME));

		Map<Long, String> teamNames = teamNames(page.getContent().stream().map(User::getTeamId)
				.filter(Objects::nonNull).collect(Collectors.toSet()));
		return PageResponse.of(page, user -> userMapper.toResponse(user,
				user.getTeamId() == null ? null : teamNames.get(user.getTeamId())));
	}

	@Transactional(readOnly = true)
	public UserResponse get(Long id, CurrentUser currentUser) {
		return toResponse(findVisible(id, currentUser));
	}

	@Transactional
	public UserResponse create(CreateUserRequest request) {
		String email = User.normalizeEmail(request.email());
		if (userRepository.existsByEmail(email)) {
			throw emailExists();
		}
		User user = new User(email, passwordEncoder.encode(request.password()), request.fullName(),
				request.role(), checkedTeam(request.teamId()));
		return toResponse(saveCheckingEmail(user));
	}

	@Transactional
	public UserResponse update(Long id, UpdateUserRequest request) {
		User user = findUser(id);
		String email = User.normalizeEmail(request.email());
		if (userRepository.existsByEmailAndIdNot(email, id)) {
			throw emailExists();
		}
		if (user.getRole() == Role.ADMIN && request.role() != Role.ADMIN) {
			ensureAnotherActiveAdmin(user);
		}
		user.updateProfile(email, request.fullName(), request.role(), checkedTeam(request.teamId()));
		return toResponse(saveCheckingEmail(user));
	}

	// Khóa tài khoản: không đăng nhập được nữa và mọi phiên đang mở bị thu hồi
	@Transactional
	public UserResponse deactivate(Long id, CurrentUser currentUser) {
		if (id.equals(currentUser.id())) {
			throw new BusinessException(HttpStatus.CONFLICT, CANNOT_DEACTIVATE_SELF,
					"Bạn không thể tự khóa tài khoản của mình.");
		}
		User user = findUser(id);
		if (user.isActive() && user.getRole() == Role.ADMIN) {
			ensureAnotherActiveAdmin(user);
		}
		user.deactivate();
		refreshTokenRepository.revokeAllActiveOfUser(id, clock.instant());
		return toResponse(user);
	}

	@Transactional
	public UserResponse activate(Long id) {
		User user = findUser(id);
		user.activate();
		return toResponse(user);
	}

	// Đặt lại mật khẩu (nhân viên quên mật khẩu); các phiên cũ bị thu hồi
	@Transactional
	public void resetPassword(Long id, ResetPasswordRequest request) {
		User user = findUser(id);
		user.changePasswordHash(passwordEncoder.encode(request.newPassword()));
		refreshTokenRepository.revokeAllActiveOfUser(id, clock.instant());
	}

	private Specification<User> visibleTo(CurrentUser currentUser) {
		return switch (currentUser.role()) {
			case ADMIN -> null;
			case MANAGER -> UserSpecifications.idIn(userService.getManagedMemberIds(currentUser.id()));
			// Controller đã chặn; chặn thêm ở đây phòng khi service được gọi từ nơi khác
			case SALE, DESIGNER -> (root, query, cb) -> cb.disjunction();
		};
	}

	private User findVisible(Long id, CurrentUser currentUser) {
		boolean visible = currentUser.is(Role.ADMIN)
				|| (currentUser.is(Role.MANAGER) && userService.getManagedMemberIds(currentUser.id()).contains(id));
		if (!visible) {
			throw userNotFound();
		}
		return findUser(id);
	}

	private User findUser(Long id) {
		return userRepository.findById(id).orElseThrow(UserManagementService::userNotFound);
	}

	// Khóa các dòng ADMIN đang hoạt động: hai người cùng hạ quyền / khóa hai ADMIN cuối một lúc sẽ chạy lần lượt
	private void ensureAnotherActiveAdmin(User target) {
		long otherAdmins = userRepository.lockActiveAdmins().stream()
				.filter(admin -> !admin.getId().equals(target.getId()))
				.count();
		if (otherAdmins == 0) {
			throw new BusinessException(HttpStatus.CONFLICT, LAST_ADMIN,
					"Hệ thống cần ít nhất một quản trị viên đang hoạt động.");
		}
	}

	private Long checkedTeam(Long teamId) {
		if (teamId != null && !teamRepository.existsById(teamId)) {
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, INVALID_TEAM, "Nhóm không tồn tại.");
		}
		return teamId;
	}

	// Ràng buộc unique trong DB là chốt cuối khi hai request tạo cùng email một lúc
	private User saveCheckingEmail(User user) {
		try {
			return userRepository.saveAndFlush(user);
		} catch (DataIntegrityViolationException e) {
			throw emailExists();
		}
	}

	private UserResponse toResponse(User user) {
		return userMapper.toResponse(user, user.getTeamId() == null ? null
				: teamNames(Set.of(user.getTeamId())).get(user.getTeamId()));
	}

	private Map<Long, String> teamNames(Set<Long> teamIds) {
		if (teamIds.isEmpty()) {
			return Map.of();
		}
		return teamRepository.findAllById(teamIds).stream().collect(Collectors.toMap(Team::getId, Team::getName));
	}

	private static BusinessException userNotFound() {
		return new BusinessException(HttpStatus.NOT_FOUND, USER_NOT_FOUND, "Không tìm thấy người dùng.");
	}

	private static BusinessException emailExists() {
		return new BusinessException(HttpStatus.CONFLICT, EMAIL_EXISTS, "Email này đã có tài khoản khác dùng.");
	}

}
