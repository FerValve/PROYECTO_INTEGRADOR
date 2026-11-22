package com.aisa.almacenapi.dto.response;

import java.time.LocalDateTime;

public record ProductoResponse(
        Long id,
        String codigo,
        String descripcion,
        Long categoriaId,
        String categoriaNombre,
        Long unidadMedidaId,
        String unidadMedidaNombre,
        String unidadMedidaAbreviatura,
        int stockMinimo,
        int stockActual,
        boolean activo,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
