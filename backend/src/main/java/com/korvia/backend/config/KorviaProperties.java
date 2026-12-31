package com.korvia.backend.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

@Validated
@ConfigurationProperties(prefix = "korvia")
public record KorviaProperties(@Valid Jwt jwt, @Valid Cors cors) {

    public record Jwt(
            @NotBlank @Size(min = 32, message = "KORVIA_JWT_SECRET precisa ter pelo menos 32 caracteres")
            String secret,
            @Min(1) @Max(60) long accessTokenMinutes,
            @Min(1) @Max(90) long refreshTokenDays) {

        public Jwt {
            if (secret != null && secret.startsWith("substitua")) {
                throw new IllegalArgumentException(
                        "KORVIA_JWT_SECRET ainda contém o valor de exemplo. Gere uma chave aleatória.");
            }
        }
    }

    public record Cors(@NotEmpty List<String> allowedOrigins) {
    }
}
