package com.mocan.crm.project;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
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
import com.mocan.crm.project.dto.DesignMilestoneResponse;
import com.mocan.crm.project.dto.MilestoneEventResponse;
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
 * Giai đoạn đi theo quy trình của loại dự án, tới từng bước, lùi một bước phải ghi lý do; bàn giao hồ sơ thiết kế,
 * bàn giao thi công và hủy là trạng thái cuối. Rời giai đoạn thiết kế phải được khách duyệt đủ các mốc thiết kế.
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
	static final String TYPE_CHANGE_NOT_ALLOWED = "TYPE_CHANGE_NOT_ALLOWED";
	static final String DESIGN_NOT_APPROVED = "DESIGN_NOT_APPROVED";
	static final String MILESTONE_NOT_IN_DESIGN = "MILESTONE_NOT_IN_DESIGN";
	static final String MILESTONE_ALREADY_APPROVED = "MILESTONE_ALREADY_APPROVED";
	static final String MILESTONE_NOTE_REQUIRED = "MILESTONE_NOTE_REQUIRED";
	static final String INVALID_WARRANTY = "INVALID_WARRANTY";

	static final int DEFAULT_WARRANTY_MONTHS = 12;
	static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	static final int BOARD_CARDS_PER_STAGE = 20;

	private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id"));
	// Trên bảng, dự án nằm ở giai đoạn lâu nhất lên đầu cột để không bị bỏ quên
	private static final Sort LONGEST_WAITING_FIRST = Sort.by(Sort.Order.asc("stageEnteredAt"), Sort.Order.asc("id"));
	private static final Pattern CODE = Pattern.compile("^(?:DA)?0*(\\d{1,9})$");

	private final ProjectRepository projectRepository;
	private final ProjectStageChangeRepository stageChangeRepository;
	private final ProjectMilestoneEventRepository milestoneEventRepository;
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
				search.type() == null ? null : (root, query, cb) -> cb.equal(root.get("type"), search.type()),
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
	public ProjectBoardResponse board(CurrentUser user, Long storeId, ProjectType requestedType) {
		ProjectType type = requestedType == null ? ProjectType.DESIGN_AND_BUILD : requestedType;
		Specification<Project> visible = Specification.allOf(Arrays.asList(visibleTo(user),
				storeId == null ? null : (root, query, cb) -> cb.equal(root.get("storeId"), storeId),
				(root, query, cb) -> cb.equal(root.get("type"), type)));
		Map<ProjectStage, List<Project>> cards = new EnumMap<>(ProjectStage.class);
		Map<ProjectStage, Long> counts = new EnumMap<>(ProjectStage.class);
		for (ProjectStage stage : type.pipeline()) {
			Specification<Project> inStage = Specification.allOf(Arrays.asList(visible, inStage(stage)));
			counts.put(stage, projectRepository.count(inStage));
			cards.put(stage, projectRepository.findAll(inStage,
					PageRequest.of(0, BOARD_CARDS_PER_STAGE, LONGEST_WAITING_FIRST)).getContent());
		}
		Names names = namesOf(cards.values().stream().flatMap(List::stream).toList());
		List<ProjectBoardResponse.Column> columns = type.pipeline().stream()
				.map(stage -> new ProjectBoardResponse.Column(stage, counts.get(stage),
						cards.get(stage).stream().map(project -> toSummary(project, names)).toList()))
				.toList();
		long cancelled = projectRepository.count(
				Specification.allOf(Arrays.asList(visible, inStage(ProjectStage.CANCELLED))));
		return new ProjectBoardResponse(type, columns, cancelled);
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
		ProjectType type = request.type() == null ? ProjectType.DESIGN_AND_BUILD : request.type();
		Project project = new Project(type, customer.id(), ownerId, user.id(), now);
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
		if (request.type() != null && request.type() != project.getType()) {
			if (!ProjectType.isShared(project.getStage())) {
				throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, TYPE_CHANGE_NOT_ALLOWED,
						"Chỉ đổi loại dự án khi còn ở giai đoạn khảo sát hoặc thiết kế.");
			}
			project.changeType(request.type());
		}
		project.assignStore(resolveStore(request.storeId(), project.getStoreId(), project.getOwnerId(), user));
		fill(project, request);
		return toResponse(project);
	}

	@Transactional
	public ProjectResponse changeStage(Long id, StageChangeRequest request, CurrentUser user) {
		Project project = findVisibleOpen(id, user);
		ProjectStage current = project.getStage();
		ProjectStage target = request.stage();
		ProjectType type = project.getType();
		boolean back = type.isPrevious(current, target);
		if (!type.isNext(current, target) && !back) {
			throw new BusinessException(HttpStatus.CONFLICT, INVALID_STAGE_CHANGE, target == ProjectStage.CANCELLED
					? "Muốn hủy dự án thì dùng chức năng hủy và ghi lý do."
					: "Chỉ chuyển sang giai đoạn liền sau, hoặc lùi về giai đoạn liền trước.");
		}
		if (back && (request.note() == null || request.note().isBlank())) {
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, STAGE_NOTE_REQUIRED,
					"Lùi giai đoạn thì ghi lý do để cả nhóm biết vì sao.");
		}
		if (!back && current == ProjectStage.DESIGN) {
			requireDesignApproved(project.getId());
		}
		Instant now = clock.instant();
		if (target == ProjectStage.HANDOVER) {
			project.handOver(now, warrantyUntil(request.warrantyUntil(), now));
		} else {
			project.moveTo(target, now);
		}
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

	// Khách duyệt một mốc thiết kế (chỉ khi dự án đang ở giai đoạn thiết kế)
	@Transactional
	public ProjectResponse approveMilestone(Long id, DesignMilestone milestone, String note, CurrentUser user) {
		Project project = findVisibleInDesign(id, user);
		if (milestoneStates(project.getId()).get(milestone).approved()) {
			throw new BusinessException(HttpStatus.CONFLICT, MILESTONE_ALREADY_APPROVED,
					"Mốc này đã được duyệt; khách muốn sửa thì ghi yêu cầu sửa.");
		}
		milestoneEventRepository.save(new ProjectMilestoneEvent(project.getId(), milestone,
				MilestoneEventType.APPROVED, note, user.id(), clock.instant()));
		return toResponse(project);
	}

	// Khách yêu cầu sửa một mốc; mốc đã duyệt cũng quay về chưa duyệt
	@Transactional
	public ProjectResponse requestRevision(Long id, DesignMilestone milestone, String note, CurrentUser user) {
		if (note == null || note.isBlank()) {
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, MILESTONE_NOTE_REQUIRED,
					"Ghi khách muốn sửa gì để nhà thiết kế làm theo.");
		}
		Project project = findVisibleInDesign(id, user);
		milestoneEventRepository.save(new ProjectMilestoneEvent(project.getId(), milestone,
				MilestoneEventType.REVISION, note, user.id(), clock.instant()));
		return toResponse(project);
	}

	// ----- Nội bộ -----

	private Project findVisibleInDesign(Long id, CurrentUser user) {
		Project project = findVisibleOpen(id, user);
		if (project.getStage() != ProjectStage.DESIGN) {
			throw new BusinessException(HttpStatus.CONFLICT, MILESTONE_NOT_IN_DESIGN,
					"Chỉ ghi duyệt hoặc yêu cầu sửa thiết kế khi dự án đang ở giai đoạn thiết kế.");
		}
		return project;
	}

	private void requireDesignApproved(Long projectId) {
		long pending = milestoneStates(projectId).values().stream().filter(state -> !state.approved()).count();
		if (pending > 0) {
			throw new BusinessException(HttpStatus.CONFLICT, DESIGN_NOT_APPROVED,
					"Khách chưa duyệt đủ thiết kế: còn " + pending + " mốc chưa duyệt.");
		}
	}

	// Bỏ trống là 12 tháng từ ngày bàn giao; không được trước ngày bàn giao
	private LocalDate warrantyUntil(LocalDate requested, Instant now) {
		LocalDate today = LocalDate.ofInstant(now, BUSINESS_ZONE);
		if (requested == null) {
			return today.plusMonths(DEFAULT_WARRANTY_MONTHS);
		}
		if (requested.isBefore(today)) {
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, INVALID_WARRANTY,
					"Hạn bảo hành không được trước ngày bàn giao.");
		}
		return requested;
	}

	private record MilestoneState(DesignMilestone milestone, boolean approved, int revisionCount,
			ProjectMilestoneEvent approval) {
	}

	private Map<DesignMilestone, MilestoneState> milestoneStates(Long projectId) {
		return milestoneStates(milestoneEventRepository.findByProjectIdOrderByIdAsc(projectId));
	}

	// Trạng thái mỗi mốc là lần ghi gần nhất; đủ ba mốc theo thứ tự kể cả mốc chưa có lần ghi nào
	private static Map<DesignMilestone, MilestoneState> milestoneStates(List<ProjectMilestoneEvent> events) {
		Map<DesignMilestone, MilestoneState> states = new EnumMap<>(DesignMilestone.class);
		for (DesignMilestone milestone : DesignMilestone.values()) {
			List<ProjectMilestoneEvent> own = events.stream().filter(e -> e.getMilestone() == milestone).toList();
			ProjectMilestoneEvent last = own.isEmpty() ? null : own.get(own.size() - 1);
			boolean approved = last != null && last.getType() == MilestoneEventType.APPROVED;
			int revisions = (int) own.stream().filter(e -> e.getType() == MilestoneEventType.REVISION).count();
			states.put(milestone, new MilestoneState(milestone, approved, revisions, approved ? last : null));
		}
		return states;
	}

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
				names.stores().get(p.getStoreId()), p.getDesignerId(), names.user(p.getDesignerId()), p.getType(),
				p.getStage(), p.getStageEnteredAt(), p.getBudget(), p.getExpectedHandoverDate(), p.getWarrantyUntil(),
				p.getUpdatedAt());
	}

	private ProjectResponse toResponse(Project p) {
		List<ProjectStageChange> changes = stageChangeRepository.findByProjectIdOrderByIdAsc(p.getId());
		List<ProjectMilestoneEvent> events = milestoneEventRepository.findByProjectIdOrderByIdAsc(p.getId());
		List<Long> userIds = new ArrayList<>(Stream.of(p.getOwnerId(), p.getDesignerId(), p.getCreatedBy())
				.filter(Objects::nonNull).toList());
		changes.forEach(change -> userIds.add(change.getChangedBy()));
		events.forEach(event -> userIds.add(event.getCreatedBy()));
		Map<Long, String> users = userService.getFullNames(userIds.stream().distinct().toList());
		Map<Long, String> customers = customerService.getFullNames(List.of(p.getCustomerId()));
		Map<Long, String> stores = storeService.getNames(List.of(p.getStoreId()));
		List<StageChangeResponse> history = changes.stream()
				.map(c -> new StageChangeResponse(c.getFromStage(), c.getToStage(), c.getNote(), c.getChangedBy(),
						users.get(c.getChangedBy()), c.getChangedAt()))
				.toList();
		List<DesignMilestoneResponse> milestones = milestoneStates(events).values().stream()
				.map(state -> {
					ProjectMilestoneEvent approval = state.approval();
					return new DesignMilestoneResponse(state.milestone(), state.approved(), state.revisionCount(),
							approval == null ? null : approval.getCreatedAt(),
							approval == null ? null : approval.getCreatedBy(),
							approval == null ? null : users.get(approval.getCreatedBy()));
				})
				.toList();
		List<MilestoneEventResponse> milestoneHistory = events.stream()
				.map(e -> new MilestoneEventResponse(e.getMilestone(), e.getType(), e.getNote(), e.getCreatedBy(),
						users.get(e.getCreatedBy()), e.getCreatedAt()))
				.toList();
		return new ProjectResponse(p.getId(), Project.codeOf(p.getId()), p.getName(), p.getCustomerId(),
				customers.get(p.getCustomerId()), p.getOwnerId(), users.get(p.getOwnerId()), p.getStoreId(),
				stores.get(p.getStoreId()), p.getDesignerId(),
				p.getDesignerId() == null ? null : users.get(p.getDesignerId()), p.getType(), p.getStage(),
				p.getStageEnteredAt(), p.getAddress(), p.getBudget(), p.getExpectedHandoverDate(), p.getDescription(),
				p.getCancelReason(), p.getWarrantyUntil(), history, milestones, milestoneHistory, p.getCreatedBy(),
				users.get(p.getCreatedBy()), p.getCreatedAt(), p.getUpdatedAt());
	}

	private static BusinessException notFound() {
		return new BusinessException(HttpStatus.NOT_FOUND, PROJECT_NOT_FOUND, "Không tìm thấy dự án.");
	}

}
