package com.korvia.backend.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** Garante que configurações inseguras são recusadas antes de a aplicação subir. */
class KorviaPropertiesTest {

    @Test
    void acceptsStrongSecret() {
        assertThatCode(() -> new KorviaProperties.Jwt(
                "chave-aleatoria-com-mais-de-trinta-e-dois-caracteres", 15, 7))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsExampleValueCopiedFromEnvExample() {
        assertThatThrownBy(() -> new KorviaProperties.Jwt(
                "substitua_por_uma_chave_aleatoria_de_pelo_menos_32_caracteres", 15, 7))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("valor de exemplo");
    }
}
