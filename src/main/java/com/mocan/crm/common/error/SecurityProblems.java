package com.mocan.crm.common.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * ProblemDetail cho lỗi 401 / 403, dùng chung cho filter bảo mật và {@link GlobalExceptionHandler}
 * để frontend nhận cùng một dạng lỗi dù bị chặn ở đâu.
 */
public final class SecurityProblems {

	private SecurityProblems() {
	}

	public static ProblemDetail unauthorized() {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED,
				"Bạn cần đăng nhập, hoặc phiên đăng nhập đã hết hạn.");
		problem.setProperty(GlobalExceptionHandler.CODE, "UNAUTHORIZED");
		return problem;
	}

	public static ProblemDetail forbidden() {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN,
				"Bạn không có quyền thực hiện thao tác này.");
		problem.setProperty(GlobalExceptionHandler.CODE, "FORBIDDEN");
		return problem;
	}

}
