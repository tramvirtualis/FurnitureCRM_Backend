package com.mocan.crm.project;

import java.net.URI;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mocan.crm.auth.CurrentUser;
import com.mocan.crm.common.web.PageResponse;
import com.mocan.crm.project.dto.CancelProjectRequest;
import com.mocan.crm.project.dto.MilestoneNoteRequest;
import com.mocan.crm.project.dto.ProjectBoardResponse;
import com.mocan.crm.project.dto.ProjectRequest;
import com.mocan.crm.project.dto.ProjectResponse;
import com.mocan.crm.project.dto.ProjectSearchRequest;
import com.mocan.crm.project.dto.ProjectSummaryResponse;
import com.mocan.crm.project.dto.StageChangeRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/projects")
@RequiredArgsConstructor
@Tag(name = "Projects", description = "Dự án trọn gói (ADMIN, MANAGER, SALE theo phạm vi; DESIGNER xem và chuyển giai đoạn dự án được giao)")
class ProjectController {

	private static final String SELLERS = "hasAnyRole('ADMIN', 'MANAGER', 'SALE')";

	private final ProjectService projectService;

	@GetMapping
	@Operation(summary = "Danh sách dự án, có lọc và phân trang", description = "Mới cập nhật trước.")
	@ApiResponse(responseCode = "200", description = "Một trang dự án")
	PageResponse<ProjectSummaryResponse> search(@Valid @ParameterObject @ModelAttribute ProjectSearchRequest search,
			@AuthenticationPrincipal Jwt jwt) {
		return projectService.search(search, CurrentUser.from(jwt));
	}

	@GetMapping("/board")
	@Operation(summary = "Bảng kéo thả theo giai đoạn",
			description = "Mỗi giai đoạn (trừ hủy) một cột: số dự án và tối đa 20 dự án, nằm ở giai đoạn đó lâu nhất trước.")
	@ApiResponse(responseCode = "200", description = "Các cột theo thứ tự làm việc")
	ProjectBoardResponse board(@AuthenticationPrincipal Jwt jwt,
			@Parameter(description = "Chỉ dự án của chi nhánh này; bỏ trống là mọi chi nhánh")
			@RequestParam(required = false) Long storeId,
			@Parameter(description = "Loại dự án; bỏ trống là thiết kế và thi công")
			@RequestParam(required = false) ProjectType type) {
		return projectService.board(CurrentUser.from(jwt), storeId, type);
	}

	@GetMapping("/{id}")
	@Operation(summary = "Chi tiết dự án kèm lịch sử chuyển giai đoạn")
	@ApiResponse(responseCode = "200", description = "Thông tin dự án")
	@ApiResponse(responseCode = "404", description = "Không có hoặc ngoài phạm vi (code PROJECT_NOT_FOUND)")
	ProjectResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
		return projectService.get(id, CurrentUser.from(jwt));
	}

	@PostMapping
	@PreAuthorize(SELLERS)
	@Operation(summary = "Tạo dự án", description = "Bắt đầu ở giai đoạn khảo sát; thuộc sale đang phụ trách khách.")
	@ApiResponse(responseCode = "201", description = "Đã tạo, header Location trỏ tới dự án mới")
	@ApiResponse(responseCode = "422", description = "Khách ngoài phạm vi hoặc nhà thiết kế không hợp lệ (code INVALID_CUSTOMER, INVALID_DESIGNER)")
	ResponseEntity<ProjectResponse> create(@Valid @RequestBody ProjectRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		ProjectResponse created = projectService.create(request, CurrentUser.from(jwt));
		return ResponseEntity.created(URI.create("/api/v1/projects/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	@PreAuthorize(SELLERS)
	@Operation(summary = "Sửa thông tin dự án", description = "Không đổi được khách. Dự án đã bàn giao hoặc hủy thì không sửa được.")
	@ApiResponse(responseCode = "200", description = "Đã cập nhật")
	@ApiResponse(responseCode = "409", description = "Dự án đã đóng (code PROJECT_CLOSED)")
	@ApiResponse(responseCode = "422", description = "Đổi khách hoặc nhà thiết kế không hợp lệ (code CUSTOMER_CHANGE_NOT_ALLOWED, INVALID_DESIGNER)")
	ProjectResponse update(@PathVariable Long id, @Valid @RequestBody ProjectRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		return projectService.update(id, request, CurrentUser.from(jwt));
	}

	@PostMapping("/{id}/stage")
	@Operation(summary = "Chuyển giai đoạn",
			description = "Sang giai đoạn liền sau, hoặc lùi về giai đoạn liền trước kèm lý do. Nhà thiết kế được giao cũng chuyển được.")
	@ApiResponse(responseCode = "200", description = "Đã chuyển; trả về dự án kèm lịch sử")
	@ApiResponse(responseCode = "409", description = "Nhảy cóc, dự án đã đóng hoặc thiết kế chưa duyệt đủ (code INVALID_STAGE_CHANGE, PROJECT_CLOSED, DESIGN_NOT_APPROVED)")
	@ApiResponse(responseCode = "422", description = "Lùi mà không ghi lý do, hạn bảo hành trước ngày bàn giao (code STAGE_NOTE_REQUIRED, INVALID_WARRANTY)")
	ProjectResponse changeStage(@PathVariable Long id, @Valid @RequestBody StageChangeRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		return projectService.changeStage(id, request, CurrentUser.from(jwt));
	}

	@PostMapping("/{id}/milestones/{milestone}/approve")
	@Operation(summary = "Ghi khách duyệt một mốc thiết kế",
			description = "Chỉ khi dự án đang ở giai đoạn thiết kế. Duyệt đủ ba mốc mới rời giai đoạn thiết kế được.")
	@ApiResponse(responseCode = "200", description = "Đã ghi; trả về dự án kèm trạng thái các mốc")
	@ApiResponse(responseCode = "409", description = "Không ở giai đoạn thiết kế hoặc mốc đã duyệt (code MILESTONE_NOT_IN_DESIGN, MILESTONE_ALREADY_APPROVED)")
	ProjectResponse approveMilestone(@PathVariable Long id, @PathVariable DesignMilestone milestone,
			@Valid @RequestBody(required = false) MilestoneNoteRequest request, @AuthenticationPrincipal Jwt jwt) {
		return projectService.approveMilestone(id, milestone, request == null ? null : request.note(),
				CurrentUser.from(jwt));
	}

	@PostMapping("/{id}/milestones/{milestone}/revisions")
	@Operation(summary = "Ghi khách yêu cầu sửa một mốc thiết kế",
			description = "Bắt buộc ghi sửa gì. Mốc đã duyệt cũng quay về chưa duyệt.")
	@ApiResponse(responseCode = "200", description = "Đã ghi")
	@ApiResponse(responseCode = "409", description = "Không ở giai đoạn thiết kế (code MILESTONE_NOT_IN_DESIGN)")
	@ApiResponse(responseCode = "422", description = "Thiếu ghi chú (code MILESTONE_NOTE_REQUIRED)")
	ProjectResponse requestRevision(@PathVariable Long id, @PathVariable DesignMilestone milestone,
			@Valid @RequestBody MilestoneNoteRequest request, @AuthenticationPrincipal Jwt jwt) {
		return projectService.requestRevision(id, milestone, request.note(), CurrentUser.from(jwt));
	}

	@PostMapping("/{id}/cancel")
	@PreAuthorize(SELLERS)
	@Operation(summary = "Hủy dự án", description = "Bắt buộc ghi lý do. Dự án đã bàn giao không hủy được.")
	@ApiResponse(responseCode = "200", description = "Đã hủy")
	@ApiResponse(responseCode = "409", description = "Dự án đã đóng (code PROJECT_CLOSED)")
	ProjectResponse cancel(@PathVariable Long id, @Valid @RequestBody CancelProjectRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		return projectService.cancel(id, request.reason(), CurrentUser.from(jwt));
	}

}
