package com.aisa.almacenapi.asistente.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(
        @NotBlank(message = "El mensaje es obligatorio")
        @Size(max = 300, message = "El mensaje no puede superar los 300 caracteres")
        String mensaje
) {
}
