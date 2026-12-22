package com.acciora.auth.api.dto;

import com.acciora.auth.domain.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
		@NotBlank @Email @Size(max = 255) String email,
		@NotBlank @Size(min = 12, max = 128) String password,
		@NotBlank @Size(min = 2, max = 120) String displayName,
		Role role) {
}
