package com.aisa.almacenapi.service;

import com.aisa.almacenapi.entity.enums.EstadoMovimiento;
import com.aisa.almacenapi.entity.enums.MotivoMovimiento;
import com.aisa.almacenapi.entity.enums.TipoMovimiento;
import com.aisa.almacenapi.reporte.AgrupacionMovimientos;
import com.aisa.almacenapi.reporte.Reporte;
import java.time.LocalDate;

public interface ReporteService {

    Reporte existencias(Long categoriaId);

    Reporte movimientos(LocalDate fechaDesde, LocalDate fechaHasta, TipoMovimiento tipo,
                        EstadoMovimiento estado, Long proveedorId, MotivoMovimiento motivo,
                        AgrupacionMovimientos agrupacion);

    Reporte kardex(Long productoId, LocalDate fechaDesde, LocalDate fechaHasta);
}
