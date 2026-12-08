package com.mocan.crm.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import com.mocan.crm.common.error.ProblemDetailSecurityHandler;

/**
 * Xác thực bằng JWT (header {@code Authorization: Bearer <access token>}), không dùng session.
 * Mở health, tài liệu API, các endpoint đăng nhập và file ảnh sản phẩm; còn lại phải có token hợp lệ.
 * Phân quyền chi tiết theo vai trò đặt bằng {@code @PreAuthorize} ở controller.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

	private static final String[] PUBLIC_PATHS = {
			"/actuator/health",
			"/actuator/health/**",
			"/swagger-ui.html",
			"/swagger-ui/**",
			"/v3/api-docs/**",
	};

	private static final String[] PUBLIC_AUTH_ENDPOINTS = {
			"/api/v1/auth/login",
			"/api/v1/auth/refresh",
			"/api/v1/auth/logout",
	};

	// File ảnh sản phẩm: thẻ <img> của trình duyệt không gửi được token; tên file là UUID nên không dò được
	private static final String PUBLIC_IMAGES = "/api/v1/product-images/*";

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationConverter jwtAuthenticationConverter,
			ProblemDetailSecurityHandler securityHandler) throws Exception {
		return http
				// API REST không dùng cookie phiên nên không cần CSRF
				.csrf(AbstractHttpConfigurer::disable)
				.cors(Customizer.withDefaults())
				.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(auth -> auth
						.requestMatchers(PUBLIC_PATHS).permitAll()
						.requestMatchers(HttpMethod.POST, PUBLIC_AUTH_ENDPOINTS).permitAll()
						.requestMatchers(HttpMethod.GET, PUBLIC_IMAGES).permitAll()
						.anyRequest().authenticated())
				.oauth2ResourceServer(oauth2 -> oauth2
						.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
						.authenticationEntryPoint(securityHandler)
						.accessDeniedHandler(securityHandler))
				.exceptionHandling(e -> e
						.authenticationEntryPoint(securityHandler)
						.accessDeniedHandler(securityHandler))
				.build();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

}
