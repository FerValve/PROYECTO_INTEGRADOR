package com.aisa.almacenapi.dto.response;

import com.aisa.almacenapi.entity.enums.EstadoMovimiento;
import com.aisa.almacenapi.entity.enums.MotivoMovimiento;
import com.aisa.almacenapi.entity.enums.TipoDocumento;
import com.aisa.almacenapi.entity.enums.TipoMovimiento;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record MovimientoResumenResponse(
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
        String usuarioNombre,
        LocalDateTime createdAt
) {
}
