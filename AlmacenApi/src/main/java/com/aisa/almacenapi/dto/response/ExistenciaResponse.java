package com.aisa.almacenapi.dto.response;

import java.math.BigDecimal;

public record ExistenciaResponse(
        Long id,
        String codigo,
        String descripcion,
        Long categoriaId,
        String categoriaCodigo,
        String categoria,
        Long unidadMedidaId,
        String unidad,
        BigDecimal stockActual,
        int stockMinimo,
        BigDecimal costoPromedio,
        BigDecimal valorTotal,
        boolean bajoMinimo,
        boolean activo
) {
}
