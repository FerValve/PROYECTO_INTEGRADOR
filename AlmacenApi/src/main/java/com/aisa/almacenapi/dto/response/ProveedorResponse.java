package com.aisa.almacenapi.dto.response;

import java.time.LocalDateTime;

public record ProveedorResponse(
        Long id,
        String ruc,
        String razonSocial,
        String direccion,
        String telefono,
        String email,
        String contacto,
        boolean activo,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
