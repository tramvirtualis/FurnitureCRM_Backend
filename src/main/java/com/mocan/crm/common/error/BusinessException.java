package com.mocan.crm.common.error;

import org.springframework.http.HttpStatus;

import lombok.Getter;

/**
 * Lỗi nghiệp vụ có mã ổn định cho frontend (ví dụ {@code INVENTORY_INSUFFICIENT}).
 * Các tính năng ném exception này (hoặc lớp con) thay vì tự dựng response lỗi.
 */
@Getter
public class BusinessException extends RuntimeException {

	private final HttpStatus status;
	private final String code;

	public BusinessException(HttpStatus status, String code, String message) {
		super(message);
		this.status = status;
		this.code = code;
	}

}
