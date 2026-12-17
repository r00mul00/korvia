package com.korvia.backend.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Usado tanto para renovar a sessão quanto para o logout. */
public record RefreshTokenRequest(@NotBlank @Size(max = 200) String refreshToken) {
}
