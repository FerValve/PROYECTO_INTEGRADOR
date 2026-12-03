package com.aisa.almacenapi.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CategoriaRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void codigoEsObligatorio() {
        CategoriaRequest request = new CategoriaRequest("   ", "Herramientas", null);

        Set<ConstraintViolation<CategoriaRequest>> violations = validator.validate(request);

        assertThat(violations).anySatisfy(violation -> {
            assertThat(violation.getPropertyPath().toString()).isEqualTo("codigo");
            assertThat(violation.getMessage()).isEqualTo("El código de la categoría es obligatorio");
        });
    }

    @Test
    void codigoNoSuperaCincuentaCaracteres() {
        CategoriaRequest request = new CategoriaRequest("X".repeat(51), "Herramientas", null);

        Set<ConstraintViolation<CategoriaRequest>> violations = validator.validate(request);

        assertThat(violations).anySatisfy(violation -> {
            assertThat(violation.getPropertyPath().toString()).isEqualTo("codigo");
            assertThat(violation.getMessage()).isEqualTo("El código no puede superar los 50 caracteres");
        });
    }
}
