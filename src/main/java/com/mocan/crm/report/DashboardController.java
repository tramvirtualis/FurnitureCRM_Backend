package com.mocan.crm.report;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mocan.crm.auth.CurrentUser;
import com.mocan.crm.report.dto.DashboardSummaryResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
@Tag(name = "Dashboard", description = "Số liệu trang tổng quan (ADMIN, MANAGER, SALE trong phạm vi của mình)")
class DashboardController {

	private final DashboardService dashboardService;

	@GetMapping("/summary")
	@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SALE')")
	@Operation(summary = "Số liệu tổng quan",
			description = "Tiền thu 6 tháng, tiền còn phải thu, đơn chờ giao, cần hoàn tiền, khách mới, hàng sắp hết "
					+ "và các bước khởi đầu. SALE thấy số của mình, MANAGER của nhóm, ADMIN của cả công ty.")
	@ApiResponse(responseCode = "200", description = "Số liệu tổng quan")
	@ApiResponse(responseCode = "403", description = "DESIGNER chưa có trang tổng quan bán hàng (code FORBIDDEN)")
	DashboardSummaryResponse summary(@AuthenticationPrincipal Jwt jwt,
			@Parameter(description = "Chỉ tính số liệu của chi nhánh này; bỏ trống là mọi chi nhánh")
			@RequestParam(required = false) Long storeId) {
		return dashboardService.summary(CurrentUser.from(jwt), storeId);
	}

}
