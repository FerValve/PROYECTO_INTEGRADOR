package com.aisa.almacenapi.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Kardex valorizado de un producto en un rango de fechas (Formato 13.1 de la SUNAT).
 * {@code saldoAnterior} es null cuando el producto no tiene movimientos antes del rango.
 */
public record KardexResponse(
        LocalDate fechaDesde,
        LocalDate fechaHasta,
        String ruc,
        String razonSocial,
        String establecimiento,
        Long productoId,
        String codigoExistencia,
        String tipoExistencia,
        String descripcion,
        String unidadMedida,
        String metodoValuacion,
        KardexLineaResponse saldoAnterior,
        List<KardexLineaResponse> lineas,
        BigDecimal totalEntradasCantidad,
        BigDecimal totalEntradasCosto,
        BigDecimal totalSalidasCantidad,
        BigDecimal totalSalidasCosto,
        BigDecimal saldoFinalCantidad,
        BigDecimal saldoFinalCostoUnitario,
        BigDecimal saldoFinalCostoTotal
) {
}
