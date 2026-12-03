package com.aisa.almacenapi.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import org.junit.jupiter.api.Test;

class UnidadMedidaRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void nombreEsObligatorio() {
        UnidadMedidaRequest request = new UnidadMedidaRequest("   ");

        Set<ConstraintViolation<UnidadMedidaRequest>> violations = validator.validate(request);

        assertThat(violations).anySatisfy(violation -> {
            assertThat(violation.getPropertyPath().toString()).isEqualTo("nombre");
            assertThat(violation.getMessage()).isEqualTo("El nombre de la unidad de medida es obligatorio");
        });
    }

    @Test
    void nombreNoSuperaCincuentaCaracteres() {
        UnidadMedidaRequest request = new UnidadMedidaRequest("X".repeat(51));

        Set<ConstraintViolation<UnidadMedidaRequest>> violations = validator.validate(request);

        assertThat(violations).anySatisfy(violation -> {
            assertThat(violation.getPropertyPath().toString()).isEqualTo("nombre");
            assertThat(violation.getMessage()).isEqualTo("El nombre no puede superar los 50 caracteres");
        });
    }
}
