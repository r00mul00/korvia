package com.korvia.backend.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Dados do cadastro.
 * Senha: mínimo de 8 caracteres. O máximo de 72 respeita o limite do BCrypt, que ignora bytes além disso.
 */
public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8, max = 72, message = "A senha deve ter entre 8 e 72 caracteres") String password,
        @NotBlank @Size(max = 120) String fullName) {
}
