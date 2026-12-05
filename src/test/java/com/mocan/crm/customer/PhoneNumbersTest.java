package com.mocan.crm.customer;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PhoneNumbersTest {

	@ParameterizedTest
	@ValueSource(strings = { "0912345678", "0912 345 678", "0912.345.678", "0912-345-678", "+84 912 345 678",
			"+84912345678", "84912345678", "(091) 2345678" })
	void shouldNormalizeToTenDigits_whenFormatIsDifferent(String raw) {
		assertThat(PhoneNumbers.normalize(raw)).contains("0912345678");
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "12345", "091234567", "09123456789", "0912abc678", "+1 415 555 0100" })
	void shouldReject_whenNotAVietnameseMobileNumber(String raw) {
		assertThat(PhoneNumbers.normalize(raw)).isEmpty();
	}

}
