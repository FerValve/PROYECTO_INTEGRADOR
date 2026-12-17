package com.aisa.almacenapi.dto.response;

import com.aisa.almacenapi.entity.enums.EstadoMovimiento;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Una línea del kardex valorizado con las columnas del Formato 13.1 de la SUNAT:
 * documento, tipo de operación, entradas, salidas y saldo final.
 */
public record KardexLineaResponse(
        Long movimientoId,
        LocalDate fecha,
        String tipoDocumento,
        String tipoDocumentoDescripcion,
        String serie,
        String numero,
        String tipoOperacion,
        String tipoOperacionDescripcion,
        String detalle,
        EstadoMovimiento estado,
        boolean reversion,
        BigDecimal entradaCantidad,
        BigDecimal entradaCostoUnitario,
        BigDecimal entradaCostoTotal,
        BigDecimal salidaCantidad,
        BigDecimal salidaCostoUnitario,
        BigDecimal salidaCostoTotal,
        BigDecimal saldoCantidad,
        BigDecimal saldoCostoUnitario,
        BigDecimal saldoCostoTotal
) {
}
