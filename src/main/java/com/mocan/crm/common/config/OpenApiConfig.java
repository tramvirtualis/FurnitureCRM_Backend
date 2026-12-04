package com.mocan.crm.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * Thông tin chung của tài liệu API (Swagger UI ở {@code /swagger-ui.html}).
 * Bấm Authorize trên Swagger UI rồi dán access token lấy từ {@code POST /api/v1/auth/login}.
 */
@Configuration
public class OpenApiConfig {

	private static final String BEARER_AUTH = "bearerAuth";

	@Bean
	OpenAPI crmOpenApi() {
		return new OpenAPI()
				.info(new Info()
						.title("Furniture CRM API")
						.version("v1")
						.description("API cho CRM nội thất: bán lẻ sản phẩm và dự án nội thất trọn gói."))
				.components(new Components().addSecuritySchemes(BEARER_AUTH,
						new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
				.addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
	}

}
