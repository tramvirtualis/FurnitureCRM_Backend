package com.mocan.crm.auth;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mocan.crm.auth.dto.TeamRequest;
import com.mocan.crm.auth.dto.TeamResponse;
import com.mocan.crm.auth.dto.TeamSearchRequest;
import com.mocan.crm.common.error.BusinessException;
import com.mocan.crm.common.web.PageResponse;
import com.mocan.crm.store.StoreService;

import lombok.RequiredArgsConstructor;

/**
 * Quản lý nhóm. ADMIN thấy và sửa mọi nhóm; MANAGER chỉ xem các nhóm mình làm trưởng nhóm.
 */
@Service
@RequiredArgsConstructor
class TeamService {

	static final String TEAM_NOT_FOUND = "TEAM_NOT_FOUND";
	static final String TEAM_NAME_EXISTS = "TEAM_NAME_EXISTS";
	static final String INVALID_MANAGER = "INVALID_MANAGER";
	static final String TEAM_NOT_EMPTY = "TEAM_NOT_EMPTY";

	private final TeamRepository teamRepository;
	private final UserRepository userRepository;
	private final UserMapper userMapper;
	private final StoreService storeService;

	@Transactional(readOnly = true)
	public PageResponse<TeamResponse> search(TeamSearchRequest search, CurrentUser currentUser) {
		Pageable pageable = PageRequest.of(search.pageOrDefault(), search.sizeOrDefault(), Sort.by("name", "id"));
		Page<Team> page = currentUser.is(Role.ADMIN)
				? teamRepository.findAll(pageable)
				: teamRepository.findByManagerId(currentUser.id(), pageable);
		return toResponses(page);
	}

	@Transactional
	public TeamResponse create(TeamRequest request) {
		if (teamRepository.existsByNameIgnoreCase(request.name().trim())) {
			throw nameExists();
		}
		storeService.checkAssignable(request.storeId(), null);
		Team team = new Team(request.name(), checkedManager(request.managerId()), request.storeId());
		return toResponse(saveCheckingName(team));
	}

	@Transactional
	public TeamResponse update(Long id, TeamRequest request) {
		Team team = findTeam(id);
		if (teamRepository.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) {
			throw nameExists();
		}
		storeService.checkAssignable(request.storeId(), team.getStoreId());
		team.update(request.name(), checkedManager(request.managerId()), request.storeId());
		return toResponse(saveCheckingName(team));
	}

	// Chỉ xóa nhóm đã không còn thành viên, để không ai bị mất nhóm ngoài ý muốn
	@Transactional
	public void delete(Long id) {
		Team team = findTeam(id);
		if (userRepository.existsByTeamId(id)) {
			throw new BusinessException(HttpStatus.CONFLICT, TEAM_NOT_EMPTY,
					"Nhóm còn thành viên. Hãy chuyển các thành viên sang nhóm khác trước khi xóa.");
		}
		teamRepository.delete(team);
	}

	private Team findTeam(Long id) {
		return teamRepository.findById(id).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
				TEAM_NOT_FOUND, "Không tìm thấy nhóm."));
	}

	private Long checkedManager(Long managerId) {
		if (managerId == null) {
			return null;
		}
		boolean valid = userRepository.findById(managerId)
				.filter(User::isActive)
				.filter(user -> user.getRole() == Role.MANAGER)
				.isPresent();
		if (!valid) {
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, INVALID_MANAGER,
					"Trưởng nhóm phải là người dùng vai trò Trưởng phòng đang hoạt động.");
		}
		return managerId;
	}

	private Team saveCheckingName(Team team) {
		try {
			return teamRepository.saveAndFlush(team);
		} catch (DataIntegrityViolationException e) {
			throw nameExists();
		}
	}

	private TeamResponse toResponse(Team team) {
		return toResponses(List.of(team)).get(0);
	}

	private PageResponse<TeamResponse> toResponses(Page<Team> page) {
		List<TeamResponse> content = toResponses(page.getContent());
		return new PageResponse<>(content, page.getNumber(), page.getSize(), page.getTotalElements(),
				page.getTotalPages());
	}

	// Tên trưởng nhóm, tên chi nhánh và số thành viên lấy theo lô cho cả trang (tránh N+1)
	private List<TeamResponse> toResponses(List<Team> teams) {
		if (teams.isEmpty()) {
			return List.of();
		}
		Set<Long> managerIds = teams.stream().map(Team::getManagerId).filter(Objects::nonNull)
				.collect(Collectors.toSet());
		Map<Long, String> managerNames = managerIds.isEmpty() ? Map.of()
				: userRepository.findAllById(managerIds).stream()
						.collect(Collectors.toMap(User::getId, User::getFullName));
		Map<Long, String> storeNames = storeService.getNames(teams.stream().map(Team::getStoreId).distinct().toList());
		Map<Long, Long> memberCounts = userRepository
				.countMembersByTeamIds(teams.stream().map(Team::getId).toList()).stream()
				.collect(Collectors.toMap(UserRepository.TeamMemberCount::getTeamId,
						UserRepository.TeamMemberCount::getMemberCount));
		return teams.stream()
				.map(team -> userMapper.toResponse(team,
						team.getManagerId() == null ? null : managerNames.get(team.getManagerId()),
						storeNames.get(team.getStoreId()), memberCounts.getOrDefault(team.getId(), 0L)))
				.toList();
	}

	private static BusinessException nameExists() {
		return new BusinessException(HttpStatus.CONFLICT, TEAM_NAME_EXISTS, "Đã có nhóm trùng tên.");
	}

}
