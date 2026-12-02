package com.aisa.almacenapi.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductoResponse(
        Long id,
        String codigo,
        String descripcion,
        Long categoriaId,
        String categoriaCodigo,
        String categoriaNombre,
        Long unidadMedidaId,
        String unidadMedidaNombre,
        String unidadMedidaAbreviatura,
        int stockMinimo,
        BigDecimal stockActual,
        BigDecimal costoPromedio,
        boolean activo,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
