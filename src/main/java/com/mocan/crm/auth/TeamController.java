package com.mocan.crm.auth;

import java.net.URI;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mocan.crm.auth.dto.TeamRequest;
import com.mocan.crm.auth.dto.TeamResponse;
import com.mocan.crm.auth.dto.TeamSearchRequest;
import com.mocan.crm.common.web.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/teams")
@RequiredArgsConstructor
@Tag(name = "Teams", description = "Nhóm kinh doanh / thiết kế")
class TeamController {

	private final TeamService teamService;

	@GetMapping
	@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
	@Operation(summary = "Danh sách nhóm", description = "ADMIN thấy tất cả; MANAGER thấy các nhóm mình làm trưởng nhóm.")
	@ApiResponse(responseCode = "200", description = "Một trang nhóm, kèm tên trưởng nhóm và số thành viên")
	PageResponse<TeamResponse> search(@Valid @ParameterObject @ModelAttribute TeamSearchRequest search,
			@AuthenticationPrincipal Jwt jwt) {
		return teamService.search(search, CurrentUser.from(jwt));
	}

	@PostMapping
	@PreAuthorize("hasRole('ADMIN')")
	@Operation(summary = "Thêm nhóm")
	@ApiResponse(responseCode = "201", description = "Đã tạo")
	@ApiResponse(responseCode = "409", description = "Trùng tên nhóm (code TEAM_NAME_EXISTS)")
	@ApiResponse(responseCode = "422", description = "Trưởng nhóm không hợp lệ (code INVALID_MANAGER)")
	ResponseEntity<TeamResponse> create(@Valid @RequestBody TeamRequest request) {
		TeamResponse created = teamService.create(request);
		return ResponseEntity.created(URI.create("/api/v1/teams/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	@Operation(summary = "Sửa tên nhóm, đổi trưởng nhóm")
	@ApiResponse(responseCode = "200", description = "Đã cập nhật")
	TeamResponse update(@PathVariable Long id, @Valid @RequestBody TeamRequest request) {
		return teamService.update(id, request);
	}

	@DeleteMapping("/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Xóa nhóm", description = "Chỉ xóa được nhóm không còn thành viên.")
	@ApiResponse(responseCode = "204", description = "Đã xóa")
	@ApiResponse(responseCode = "409", description = "Nhóm còn thành viên (code TEAM_NOT_EMPTY)")
	void delete(@PathVariable Long id) {
		teamService.delete(id);
	}

}
