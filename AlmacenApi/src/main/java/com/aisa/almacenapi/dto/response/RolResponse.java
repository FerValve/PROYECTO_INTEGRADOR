package com.aisa.almacenapi.dto.response;

public record RolResponse(
        Long id,
        String nombre,
        String descripcion,
        boolean activo
) {
}
