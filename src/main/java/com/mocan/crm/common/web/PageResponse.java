package com.mocan.crm.common.web;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/**
 * Một trang dữ liệu trả ra API. Không trả thẳng {@link Page} của Spring vì dạng JSON của nó không ổn định giữa các bản.
 *
 * @param number trang hiện tại, bắt đầu từ 0
 */
public record PageResponse<T>(List<T> content, int number, int size, long totalElements, int totalPages) {

	public static <S, T> PageResponse<T> of(Page<S> page, Function<S, T> mapper) {
		return new PageResponse<>(page.getContent().stream().map(mapper).toList(), page.getNumber(), page.getSize(),
				page.getTotalElements(), page.getTotalPages());
	}

}
