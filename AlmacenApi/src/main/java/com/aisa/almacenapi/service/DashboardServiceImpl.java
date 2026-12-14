package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.response.DashboardResponse;
import com.aisa.almacenapi.dto.response.DashboardResponse.AlertaStock;
import com.aisa.almacenapi.dto.response.DashboardResponse.Indicadores;
import com.aisa.almacenapi.dto.response.DashboardResponse.MovimientoReciente;
import com.aisa.almacenapi.dto.response.DashboardResponse.ResumenMovimientos;
import com.aisa.almacenapi.dto.response.ExistenciaResponse;
import com.aisa.almacenapi.entity.Movimiento;
import com.aisa.almacenapi.entity.Proveedor;
import com.aisa.almacenapi.entity.enums.EstadoMovimiento;
import com.aisa.almacenapi.entity.enums.TipoMovimiento;
import com.aisa.almacenapi.repository.MovimientoRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** HU-13: indicadores, alertas de stock mínimo y últimos movimientos de la pantalla principal. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardServiceImpl implements DashboardService {

    private static final int ESCALA_MONTO = 2;

    private final InventarioService inventarioService;
    private final MovimientoRepository movimientoRepository;

    @Override
    public DashboardResponse obtener(boolean incluirIndicadores) {
        // Se reutiliza el cálculo de Existencias para que el valor y las alertas coincidan
        // exactamente con esa pantalla y con el reporte de existencias (HU-12).
        List<ExistenciaResponse> existencias = inventarioService
                .listarExistencias(null, null, Pageable.unpaged(Sort.by("codigo")))
                .content();

        List<AlertaStock> alertas = existencias.stream()
                .filter(e -> e.activo() && e.bajoMinimo())
                .sorted(Comparator.comparing(this::faltante).reversed()
                        .thenComparing(ExistenciaResponse::codigo))
                .map(e -> new AlertaStock(e.id(), e.codigo(), e.descripcion(), e.unidad(),
                        e.stockActual(), e.stockMinimo()))
                .toList();

        List<MovimientoReciente> recientes = movimientoRepository.findTop5ByOrderByIdDesc().stream()
                .map(this::toReciente)
                .toList();

        Indicadores indicadores = incluirIndicadores ? indicadores(existencias) : null;
        return new DashboardResponse(indicadores, alertas, recientes);
    }

    private Indicadores indicadores(List<ExistenciaResponse> existencias) {
        BigDecimal valor = existencias.stream()
                .map(ExistenciaResponse::valorTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(ESCALA_MONTO, RoundingMode.HALF_UP);
        long activos = existencias.stream().filter(ExistenciaResponse::activo).count();

        LocalDate hoy = LocalDate.now();
        LocalDate desde = hoy.withDayOfMonth(1);
        LocalDate hasta = hoy.withDayOfMonth(hoy.lengthOfMonth());

        Map<TipoMovimiento, ResumenMovimientos> resumen = new EnumMap<>(TipoMovimiento.class);
        for (Object[] fila : movimientoRepository.resumirPorTipo(
                desde, hasta, EstadoMovimiento.REGISTRADO)) {
            TipoMovimiento tipo = (TipoMovimiento) fila[0];
            long cantidad = ((Number) fila[1]).longValue();
            BigDecimal monto = ((BigDecimal) fila[2]).setScale(ESCALA_MONTO, RoundingMode.HALF_UP);
            resumen.put(tipo, new ResumenMovimientos(cantidad, monto));
        }
        ResumenMovimientos vacio = new ResumenMovimientos(0,
                BigDecimal.ZERO.setScale(ESCALA_MONTO, RoundingMode.HALF_UP));

        return new Indicadores(valor, activos, desde, hasta,
                resumen.getOrDefault(TipoMovimiento.INGRESO, vacio),
                resumen.getOrDefault(TipoMovimiento.SALIDA, vacio));
    }

    /** Unidades que faltan para llegar al stock mínimo: ordena primero los casos más urgentes. */
    private BigDecimal faltante(ExistenciaResponse e) {
        return BigDecimal.valueOf(e.stockMinimo()).subtract(e.stockActual());
    }

    private MovimientoReciente toReciente(Movimiento m) {
        Proveedor proveedor = m.getProveedor();
        return new MovimientoReciente(m.getId(), m.getTipo(), m.getMotivo(), m.getFecha(),
                m.getEstado(), m.getTipoDocumento(), m.getNumeroDocumento(),
                proveedor != null ? proveedor.getRazonSocial() : null, m.getDestino());
    }
}
