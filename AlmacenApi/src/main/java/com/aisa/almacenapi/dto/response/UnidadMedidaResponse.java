package com.aisa.almacenapi.dto.response;

public record UnidadMedidaResponse(
        Long id,
        String nombre,
        String abreviatura,
        boolean activo
) {
}
