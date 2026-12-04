package com.mocan.crm.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
		@Schema(example = "admin@mocan.local")
		@NotBlank @Email @Size(max = 255)
		String email,

		@Schema(example = "Admin@12345")
		@NotBlank @Size(max = 128)
		String password) {
}
