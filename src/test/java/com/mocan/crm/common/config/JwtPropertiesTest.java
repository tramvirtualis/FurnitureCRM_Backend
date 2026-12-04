package com.mocan.crm.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;

class JwtPropertiesTest {

	private static final String VALID_SECRET = "a-plain-text-secret-with-more-than-32-chars";

	@Test
	void shouldRejectSecret_whenShorterThan32Characters() {
		assertThatThrownBy(() -> new JwtProperties("too-short-secret", null, null, null))
				.isInstanceOf(IllegalStateException.class);
	}

	@Test
	void shouldRejectSecret_whenMissing() {
		assertThatThrownBy(() -> new JwtProperties(" ", null, null, null))
				.isInstanceOf(IllegalStateException.class);
	}

	@Test
	void shouldAcceptPlainTextSecret_andApplyDefaults() {
		JwtProperties properties = new JwtProperties(VALID_SECRET, null, null, null);

		assertThat(properties.secretKey().getEncoded()).hasSizeGreaterThanOrEqualTo(32);
		assertThat(properties.issuer()).isEqualTo("furniture-crm");
		assertThat(properties.accessTokenTtl()).isEqualTo(Duration.ofMinutes(15));
		assertThat(properties.refreshTokenTtl()).isEqualTo(Duration.ofDays(14));
	}

}
