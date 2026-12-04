package com.mocan.crm.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record TokenResponse(
		@Schema(description = "JWT gửi kèm mỗi request: Authorization: Bearer <accessToken>")
		String accessToken,

		@Schema(example = "Bearer")
		String tokenType,

		@Schema(description = "Số giây access token còn hiệu lực", example = "900")
		long expiresIn,

		@Schema(description = "Dùng một lần để lấy cặp token mới; sau khi làm mới, token này hết dùng được")
		String refreshToken,

		@Schema(description = "Số giây refresh token còn hiệu lực", example = "1209600")
		long refreshExpiresIn) {
}
