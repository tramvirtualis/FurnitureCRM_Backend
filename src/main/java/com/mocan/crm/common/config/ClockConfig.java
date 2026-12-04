package com.mocan.crm.common.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Đồng hồ dùng chung: service lấy giờ qua {@link Clock} thay vì {@code Instant.now()} để test cố định được thời gian.
 */
@Configuration
public class ClockConfig {

	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}

}
