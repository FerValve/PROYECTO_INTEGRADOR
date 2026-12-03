package com.aisa.almacenapi.dto.response;

import com.aisa.almacenapi.entity.enums.EstadoMovimiento;
import com.aisa.almacenapi.entity.enums.MotivoMovimiento;
import com.aisa.almacenapi.entity.enums.TipoDocumento;
import com.aisa.almacenapi.entity.enums.TipoMovimiento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record MovimientoResponse(
        Long id,
        TipoMovimiento tipo,
        MotivoMovimiento motivo,
        LocalDate fecha,
        EstadoMovimiento estado,
        Long proveedorId,
        String proveedorRazonSocial,
        TipoDocumento tipoDocumento,
        String numeroDocumento,
        String destino,
        String observacion,
        Long usuarioId,
        String usuarioNombre,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long anuladoPorId,
        String anuladoPorNombre,
        LocalDateTime anuladoAt,
        String motivoAnulacion,
        BigDecimal total,
        List<MovimientoDetalleResponse> detalles
) {
}
