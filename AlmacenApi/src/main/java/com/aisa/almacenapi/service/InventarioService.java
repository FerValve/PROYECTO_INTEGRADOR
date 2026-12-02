package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.request.AnulacionRequest;
import com.aisa.almacenapi.dto.request.IngresoRequest;
import com.aisa.almacenapi.dto.request.SalidaRequest;
import com.aisa.almacenapi.dto.request.SaldoInicialRequest;
import com.aisa.almacenapi.dto.response.ExistenciaResponse;
import com.aisa.almacenapi.dto.response.MovimientoResponse;
import com.aisa.almacenapi.dto.response.MovimientoResumenResponse;
import com.aisa.almacenapi.dto.response.PageResponse;
import com.aisa.almacenapi.entity.enums.EstadoMovimiento;
import com.aisa.almacenapi.entity.enums.TipoMovimiento;
import java.time.LocalDate;
import org.springframework.data.domain.Pageable;

public interface InventarioService {

    MovimientoResponse registrarSaldoInicial(SaldoInicialRequest request);

    MovimientoResponse registrarIngreso(IngresoRequest request);

    MovimientoResponse registrarSalida(SalidaRequest request);

    MovimientoResponse anular(Long id, AnulacionRequest request);

    PageResponse<MovimientoResumenResponse> listarMovimientos(TipoMovimiento tipo,
                                                              EstadoMovimiento estado,
                                                              LocalDate fechaDesde,
                                                              LocalDate fechaHasta,
                                                              Long productoId,
                                                              Pageable pageable);

    MovimientoResponse obtenerMovimiento(Long id);

    PageResponse<ExistenciaResponse> listarExistencias(Long categoriaId, String q, Pageable pageable);
}
