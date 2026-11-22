package com.aisa.almacenapi.dto.response;

import java.time.LocalDateTime;

public record UsuarioResponse(
        Long id,
        String nombreCompleto,
        String username,
        Long rolId,
        String rol,
        boolean activo,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
