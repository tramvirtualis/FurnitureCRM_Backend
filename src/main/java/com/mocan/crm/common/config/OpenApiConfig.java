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
 */
@Configuration
public class OpenApiConfig {

	private static final String BASIC_AUTH = "basicAuth";

	@Bean
	OpenAPI crmOpenApi() {
		return new OpenAPI()
				.info(new Info()
						.title("Furniture CRM API")
						.version("v1")
						.description("API cho CRM nội thất: bán lẻ sản phẩm và dự án nội thất trọn gói."))
				// Tạm dùng HTTP Basic cho tới khi có JWT
				.components(new Components().addSecuritySchemes(BASIC_AUTH,
						new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic")))
				.addSecurityItem(new SecurityRequirement().addList(BASIC_AUTH));
	}

}
