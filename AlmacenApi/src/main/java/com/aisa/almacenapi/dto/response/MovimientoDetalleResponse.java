package com.aisa.almacenapi.dto.response;

import java.math.BigDecimal;

public record MovimientoDetalleResponse(
        Long id,
        Long productoId,
        String codigo,
        String descripcion,
        String unidadMedidaAbreviatura,
        BigDecimal cantidad,
        BigDecimal costoUnitario,
        BigDecimal subtotal,
        BigDecimal saldoCantidad,
        BigDecimal saldoCostoPromedio,
        BigDecimal saldoAnuladoCantidad,
        BigDecimal saldoAnuladoCostoPromedio
) {
}
