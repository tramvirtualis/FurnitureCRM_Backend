package com.mocan.crm.customer;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Chuẩn hóa số điện thoại di động Việt Nam về một dạng duy nhất {@code 0xxxxxxxxx},
 * để "0912 345 678", "0912.345.678" và "+84 912 345 678" được coi là cùng một số khi kiểm tra trùng.
 */
final class PhoneNumbers {

	private static final Pattern NORMALIZED = Pattern.compile("0\\d{9}");

	private PhoneNumbers() {
	}

	static Optional<String> normalize(String raw) {
		if (raw == null) {
			return Optional.empty();
		}
		String digits = raw.replaceAll("[\\s.\\-()]", "");
		if (digits.startsWith("+84")) {
			digits = "0" + digits.substring(3);
		} else if (digits.startsWith("84") && digits.length() == 11) {
			digits = "0" + digits.substring(2);
		}
		return NORMALIZED.matcher(digits).matches() ? Optional.of(digits) : Optional.empty();
	}

}
