package com.aisa.almacenapi.dto.response;

import java.time.LocalDateTime;

public record CategoriaResponse(
        Long id,
        String codigo,
        String nombre,
        String descripcion,
        boolean activo,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
