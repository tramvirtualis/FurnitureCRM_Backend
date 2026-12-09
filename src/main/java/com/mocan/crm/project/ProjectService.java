package com.mocan.crm.project;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
import com.mocan.crm.project.dto.ProjectBoardResponse;
import com.mocan.crm.project.dto.ProjectRequest;
import com.mocan.crm.project.dto.ProjectResponse;
import com.mocan.crm.project.dto.ProjectSearchRequest;
import com.mocan.crm.project.dto.ProjectSummaryResponse;
import com.mocan.crm.project.dto.StageChangeRequest;
import com.mocan.crm.project.dto.StageChangeResponse;
import com.mocan.crm.store.StoreService;

import lombok.RequiredArgsConstructor;

/**
 * Dự án trọn gói và các giai đoạn. Phạm vi như đơn hàng: ADMIN thấy tất cả, MANAGER thấy dự án của nhóm mình,
 * SALE thấy dự án mình phụ trách; DESIGNER thấy dự án được giao cho mình. Dự án ngoài phạm vi trả 404.
 * Giai đoạn chỉ đi tới từng bước, lùi một bước phải ghi lý do; bàn giao và hủy là trạng thái cuối.
 */
@Service
@RequiredArgsConstructor
public class ProjectService {

	static final String PROJECT_NOT_FOUND = "PROJECT_NOT_FOUND";
	static final String PROJECT_CLOSED = "PROJECT_CLOSED";
	static final String INVALID_STAGE_CHANGE = "INVALID_STAGE_CHANGE";
	static final String STAGE_NOTE_REQUIRED = "STAGE_NOTE_REQUIRED";
	static final String INVALID_CUSTOMER = "INVALID_CUSTOMER";
	static final String CUSTOMER_CHANGE_NOT_ALLOWED = "CUSTOMER_CHANGE_NOT_ALLOWED";
	static final String INVALID_DESIGNER = "INVALID_DESIGNER";
	static final String STORE_REQUIRED = "STORE_REQUIRED";

	static final int BOARD_CARDS_PER_STAGE = 20;

	private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id"));
	// Trên bảng, dự án nằm ở giai đoạn lâu nhất lên đầu cột để không bị bỏ quên
	private static final Sort LONGEST_WAITING_FIRST = Sort.by(Sort.Order.asc("stageEnteredAt"), Sort.Order.asc("id"));
	private static final Pattern CODE = Pattern.compile("^(?:DA)?0*(\\d{1,9})$");

	private final ProjectRepository projectRepository;
	private final ProjectStageChangeRepository stageChangeRepository;
	private final CustomerService customerService;
	private final UserService userService;
	private final StoreService storeService;
	private final Clock clock;

	@Transactional(readOnly = true)
	public PageResponse<ProjectSummaryResponse> search(ProjectSearchRequest search, CurrentUser user) {
		Specification<Project> filter = Specification.allOf(Arrays.asList(
				visibleTo(user),
				matchesKeyword(search.q()),
				search.stage() == null ? null : (root, query, cb) -> cb.equal(root.get("stage"), search.stage()),
				search.customerId() == null ? null
						: (root, query, cb) -> cb.equal(root.get("customerId"), search.customerId()),
				search.storeId() == null ? null
						: (root, query, cb) -> cb.equal(root.get("storeId"), search.storeId())));
		Page<Project> page = projectRepository.findAll(filter,
				PageRequest.of(search.pageOrDefault(), search.sizeOrDefault(), NEWEST_FIRST));
		Names names = namesOf(page.getContent());
		return PageResponse.of(page, project -> toSummary(project, names));
	}

	@Transactional(readOnly = true)
	public ProjectBoardResponse board(CurrentUser user) {
		Specification<Project> visible = visibleTo(user);
		Map<ProjectStage, List<Project>> cards = new EnumMap<>(ProjectStage.class);
		Map<ProjectStage, Long> counts = new EnumMap<>(ProjectStage.class);
		for (ProjectStage stage : ProjectStage.PIPELINE) {
			Specification<Project> inStage = Specification.allOf(Arrays.asList(visible, inStage(stage)));
			counts.put(stage, projectRepository.count(inStage));
			cards.put(stage, projectRepository.findAll(inStage,
					PageRequest.of(0, BOARD_CARDS_PER_STAGE, LONGEST_WAITING_FIRST)).getContent());
		}
		Names names = namesOf(cards.values().stream().flatMap(List::stream).toList());
		List<ProjectBoardResponse.Column> columns = ProjectStage.PIPELINE.stream()
				.map(stage -> new ProjectBoardResponse.Column(stage, counts.get(stage),
						cards.get(stage).stream().map(project -> toSummary(project, names)).toList()))
				.toList();
		long cancelled = projectRepository.count(
				Specification.allOf(Arrays.asList(visible, inStage(ProjectStage.CANCELLED))));
		return new ProjectBoardResponse(columns, cancelled);
	}

	@Transactional(readOnly = true)
	public ProjectResponse get(Long id, CurrentUser user) {
		return toResponse(findVisible(id, user));
	}

	@Transactional
	public ProjectResponse create(ProjectRequest request, CurrentUser user) {
		CustomerResponse customer = requireCustomer(request.customerId(), user);
		checkDesigner(request.designerId());
		Instant now = clock.instant();
		// Dự án thuộc sale đang phụ trách khách; khách chưa chia thì thuộc người tạo
		Long ownerId = customer.ownerId() != null ? customer.ownerId() : user.id();
		Project project = new Project(customer.id(), ownerId, user.id(), now);
		project.assignStore(resolveStore(request.storeId(), null, ownerId, user));
		fill(project, request);
		projectRepository.saveAndFlush(project);
		record(project.getId(), null, ProjectStage.SURVEY, null, user, now);
		return toResponse(project);
	}

	@Transactional
	public ProjectResponse update(Long id, ProjectRequest request, CurrentUser user) {
		Project project = findVisibleOpen(id, user);
		if (!project.getCustomerId().equals(request.customerId())) {
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, CUSTOMER_CHANGE_NOT_ALLOWED,
					"Không đổi được khách của dự án; hủy dự án rồi tạo dự án mới cho khách khác.");
		}
		checkDesigner(request.designerId());
		project.assignStore(resolveStore(request.storeId(), project.getStoreId(), project.getOwnerId(), user));
		fill(project, request);
		return toResponse(project);
	}

	@Transactional
	public ProjectResponse changeStage(Long id, StageChangeRequest request, CurrentUser user) {
		Project project = findVisibleOpen(id, user);
		ProjectStage current = project.getStage();
		ProjectStage target = request.stage();
		boolean back = target.isPreviousOf(current);
		if (!target.isNextOf(current) && !back) {
			throw new BusinessException(HttpStatus.CONFLICT, INVALID_STAGE_CHANGE, target == ProjectStage.CANCELLED
					? "Muốn hủy dự án thì dùng chức năng hủy và ghi lý do."
					: "Chỉ chuyển sang giai đoạn liền sau, hoặc lùi về giai đoạn liền trước.");
		}
		if (back && (request.note() == null || request.note().isBlank())) {
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, STAGE_NOTE_REQUIRED,
					"Lùi giai đoạn thì ghi lý do để cả nhóm biết vì sao.");
		}
		Instant now = clock.instant();
		project.moveTo(target, now);
		record(project.getId(), current, target, request.note(), user, now);
		return toResponse(project);
	}

	@Transactional
	public ProjectResponse cancel(Long id, String reason, CurrentUser user) {
		Project project = findVisibleOpen(id, user);
		ProjectStage current = project.getStage();
		Instant now = clock.instant();
		project.cancel(reason, now);
		record(project.getId(), current, ProjectStage.CANCELLED, reason, user, now);
		return toResponse(project);
	}

	// ----- Nội bộ -----

	private void fill(Project project, ProjectRequest request) {
		project.updateDetails(request.name(), request.designerId(), request.address(), request.budget(),
				request.expectedHandoverDate(), request.description());
	}

	// Chi nhánh gửi lên; không gửi thì giữ chi nhánh cũ, dự án mới thì lấy theo nhóm của sale phụ trách rồi người tạo
	private Long resolveStore(Long requested, Long current, Long ownerId, CurrentUser user) {
		Long storeId = requested != null ? requested
				: current != null ? current
				: userService.findStoreIdOf(ownerId).or(() -> userService.findStoreIdOf(user.id()))
						.orElseThrow(() -> new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, STORE_REQUIRED,
								"Chọn chi nhánh nhận dự án."));
		storeService.checkAssignable(storeId, current);
		return storeId;
	}

	private void record(Long projectId, ProjectStage from, ProjectStage to, String note, CurrentUser user,
			Instant now) {
		stageChangeRepository.save(new ProjectStageChange(projectId, from, to, note, user.id(), now));
	}

	// Khách phải nằm trong phạm vi người tạo (SALE chỉ tạo dự án cho khách mình phụ trách)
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

	private void checkDesigner(Long designerId) {
		if (designerId != null && !userService.isActiveWithRole(designerId, Set.of(Role.DESIGNER))) {
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, INVALID_DESIGNER,
					"Người được giao thiết kế phải là nhà thiết kế đang làm việc.");
		}
	}

	private Project findVisible(Long id, CurrentUser user) {
		return projectRepository.findOne(Specification.allOf(Arrays.asList(
				(root, query, cb) -> cb.equal(root.get("id"), id), visibleTo(user))))
				.orElseThrow(ProjectService::notFound);
	}

	// Khóa dòng dự án tới hết transaction: hai người chuyển giai đoạn cùng lúc không ghi chồng lịch sử
	private Project findVisibleOpen(Long id, CurrentUser user) {
		Project project = findVisible(id, user);
		Project locked = projectRepository.findWithLockById(project.getId()).orElseThrow(ProjectService::notFound);
		if (locked.getStage().isClosed()) {
			throw new BusinessException(HttpStatus.CONFLICT, PROJECT_CLOSED, locked.getStage() == ProjectStage.HANDOVER
					? "Dự án đã bàn giao, không thay đổi được nữa."
					: "Dự án đã hủy, không thay đổi được nữa.");
		}
		return locked;
	}

	private Specification<Project> visibleTo(CurrentUser user) {
		return switch (user.role()) {
			case ADMIN -> null;
			case MANAGER -> {
				Set<Long> members = userService.getManagedMemberIds(user.id());
				yield (root, query, cb) -> root.get("ownerId").in(members);
			}
			case SALE -> (root, query, cb) -> cb.equal(root.get("ownerId"), user.id());
			case DESIGNER -> (root, query, cb) -> cb.equal(root.get("designerId"), user.id());
		};
	}

	private static Specification<Project> inStage(ProjectStage stage) {
		return (root, query, cb) -> cb.equal(root.get("stage"), stage);
	}

	// Tên dự án, hoặc mã DA000012 / số 12
	private static Specification<Project> matchesKeyword(String q) {
		if (q == null || q.isBlank()) {
			return null;
		}
		String keyword = q.trim();
		Matcher code = CODE.matcher(keyword.toUpperCase(Locale.ROOT));
		Long id = code.matches() ? Long.valueOf(code.group(1)) : null;
		String like = "%" + keyword.toLowerCase(Locale.ROOT).replace("%", "\\%").replace("_", "\\_") + "%";
		return (root, query, cb) -> {
			var byName = cb.like(cb.lower(root.get("name")), like, '\\');
			return id == null ? byName : cb.or(byName, cb.equal(root.get("id"), id));
		};
	}

	private record Names(Map<Long, String> customers, Map<Long, String> users, Map<Long, String> stores) {

		String user(Long id) {
			return id == null ? null : users.get(id);
		}

	}

	private Names namesOf(Collection<Project> projects) {
		List<Long> userIds = projects.stream()
				.flatMap(p -> Stream.of(p.getOwnerId(), p.getDesignerId(), p.getCreatedBy()))
				.filter(Objects::nonNull).distinct().toList();
		return new Names(
				customerService.getFullNames(projects.stream().map(Project::getCustomerId).distinct().toList()),
				userService.getFullNames(userIds),
				storeService.getNames(projects.stream().map(Project::getStoreId).distinct().toList()));
	}

	private static ProjectSummaryResponse toSummary(Project p, Names names) {
		return new ProjectSummaryResponse(p.getId(), Project.codeOf(p.getId()), p.getName(), p.getCustomerId(),
				names.customers().get(p.getCustomerId()), p.getOwnerId(), names.user(p.getOwnerId()), p.getStoreId(),
				names.stores().get(p.getStoreId()), p.getDesignerId(), names.user(p.getDesignerId()), p.getStage(), p.getStageEnteredAt(), p.getBudget(),
				p.getExpectedHandoverDate(), p.getUpdatedAt());
	}

	private ProjectResponse toResponse(Project p) {
		List<ProjectStageChange> changes = stageChangeRepository.findByProjectIdOrderByIdAsc(p.getId());
		List<Long> userIds = new ArrayList<>(Stream.of(p.getOwnerId(), p.getDesignerId(), p.getCreatedBy())
				.filter(Objects::nonNull).toList());
		changes.forEach(change -> userIds.add(change.getChangedBy()));
		Map<Long, String> users = userService.getFullNames(userIds.stream().distinct().toList());
		Map<Long, String> customers = customerService.getFullNames(List.of(p.getCustomerId()));
		Map<Long, String> stores = storeService.getNames(List.of(p.getStoreId()));
		List<StageChangeResponse> history = changes.stream()
				.map(c -> new StageChangeResponse(c.getFromStage(), c.getToStage(), c.getNote(), c.getChangedBy(),
						users.get(c.getChangedBy()), c.getChangedAt()))
				.toList();
		return new ProjectResponse(p.getId(), Project.codeOf(p.getId()), p.getName(), p.getCustomerId(),
				customers.get(p.getCustomerId()), p.getOwnerId(), users.get(p.getOwnerId()), p.getStoreId(),
				stores.get(p.getStoreId()), p.getDesignerId(),
				p.getDesignerId() == null ? null : users.get(p.getDesignerId()), p.getStage(), p.getStageEnteredAt(),
				p.getAddress(), p.getBudget(), p.getExpectedHandoverDate(), p.getDescription(), p.getCancelReason(),
				history, p.getCreatedBy(), users.get(p.getCreatedBy()), p.getCreatedAt(), p.getUpdatedAt());
	}

	private static BusinessException notFound() {
		return new BusinessException(HttpStatus.NOT_FOUND, PROJECT_NOT_FOUND, "Không tìm thấy dự án.");
	}

}
