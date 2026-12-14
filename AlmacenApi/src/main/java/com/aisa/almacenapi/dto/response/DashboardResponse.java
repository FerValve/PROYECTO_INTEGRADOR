package com.aisa.almacenapi.dto.response;

import com.aisa.almacenapi.entity.enums.EstadoMovimiento;
import com.aisa.almacenapi.entity.enums.MotivoMovimiento;
import com.aisa.almacenapi.entity.enums.TipoDocumento;
import com.aisa.almacenapi.entity.enums.TipoMovimiento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * HU-13: datos de la pantalla principal.
 * {@code indicadores} solo se envía al Administrador; para el Almacenero llega en null.
 */
public record DashboardResponse(
        Indicadores indicadores,
        List<AlertaStock> alertasStock,
        List<MovimientoReciente> ultimosMovimientos
) {

    /** Valor del inventario y movimientos del mes en curso (sin contar los anulados). */
    public record Indicadores(
            BigDecimal valorInventario,
            long productosActivos,
            LocalDate mesDesde,
            LocalDate mesHasta,
            ResumenMovimientos ingresosMes,
            ResumenMovimientos salidasMes
    ) {
    }

    public record ResumenMovimientos(long cantidad, BigDecimal monto) {
    }

    /** Producto activo cuyo stock actual está en su stock mínimo o por debajo. */
    public record AlertaStock(
            Long productoId,
            String codigo,
            String descripcion,
            String unidad,
            BigDecimal stockActual,
            int stockMinimo
    ) {
    }

    public record MovimientoReciente(
            Long id,
            TipoMovimiento tipo,
            MotivoMovimiento motivo,
            LocalDate fecha,
            EstadoMovimiento estado,
            TipoDocumento tipoDocumento,
            String numeroDocumento,
            String proveedorRazonSocial,
            String destino
    ) {
    }
}
