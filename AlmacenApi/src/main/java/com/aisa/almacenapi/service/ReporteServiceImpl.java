package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.response.ExistenciaResponse;
import com.aisa.almacenapi.dto.response.KardexLineaResponse;
import com.aisa.almacenapi.dto.response.KardexResponse;
import com.aisa.almacenapi.entity.Categoria;
import com.aisa.almacenapi.entity.Movimiento;
import com.aisa.almacenapi.entity.Proveedor;
import com.aisa.almacenapi.entity.enums.EstadoMovimiento;
import com.aisa.almacenapi.entity.enums.MotivoMovimiento;
import com.aisa.almacenapi.entity.enums.TipoDocumento;
import com.aisa.almacenapi.entity.enums.TipoMovimiento;
import com.aisa.almacenapi.exception.ResourceNotFoundException;
import com.aisa.almacenapi.exception.ValidationException;
import com.aisa.almacenapi.reporte.AgrupacionMovimientos;
import com.aisa.almacenapi.reporte.Reporte;
import com.aisa.almacenapi.reporte.Reporte.Columna;
import com.aisa.almacenapi.reporte.Reporte.Dato;
import com.aisa.almacenapi.reporte.Reporte.EstiloFila;
import com.aisa.almacenapi.reporte.Reporte.Fila;
import com.aisa.almacenapi.reporte.Reporte.Grupo;
import com.aisa.almacenapi.reporte.Reporte.TipoDato;
import com.aisa.almacenapi.repository.CategoriaRepository;
import com.aisa.almacenapi.repository.MovimientoRepository;
import com.aisa.almacenapi.repository.ProveedorRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Arma los reportes de la HU-12 (existencias valorizadas, movimientos, ingresos por proveedor,
 * salidas por motivo y kardex) sin depender del formato: PDF o Excel se eligen después.
 */
@Service
@Transactional(readOnly = true)
public class ReporteServiceImpl implements ReporteService {

    static final String SIN_DATOS = "No hay datos para exportar con los filtros seleccionados";

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final InventarioService inventarioService;
    private final KardexService kardexService;
    private final MovimientoRepository movimientoRepository;
    private final CategoriaRepository categoriaRepository;
    private final ProveedorRepository proveedorRepository;
    private final String empresa;

    public ReporteServiceImpl(InventarioService inventarioService,
                              KardexService kardexService,
                              MovimientoRepository movimientoRepository,
                              CategoriaRepository categoriaRepository,
                              ProveedorRepository proveedorRepository,
                              @Value("${app.empresa.ruc}") String ruc,
                              @Value("${app.empresa.razon-social}") String razonSocial) {
        this.inventarioService = inventarioService;
        this.kardexService = kardexService;
        this.movimientoRepository = movimientoRepository;
        this.categoriaRepository = categoriaRepository;
        this.proveedorRepository = proveedorRepository;
        this.empresa = razonSocial + " · RUC " + ruc;
    }

    // ------------------------------------------------------------------ Existencias

    @Override
    public Reporte existencias(Long categoriaId) {
        String categoria = "Todas";
        if (categoriaId != null) {
            categoria = categoriaRepository.findById(categoriaId)
                    .map(Categoria::getNombre)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Categoría no encontrada con id " + categoriaId));
        }
        List<ExistenciaResponse> existencias = inventarioService
                .listarExistencias(categoriaId, null, Pageable.unpaged(Sort.by("codigo")))
                .content();
        if (existencias.isEmpty()) {
            throw new ResourceNotFoundException(SIN_DATOS);
        }

        List<Fila> filas = new ArrayList<>();
        BigDecimal valorTotal = BigDecimal.ZERO;
        int bajoMinimo = 0;
        for (ExistenciaResponse e : existencias) {
            filas.add(fila(e.bajoMinimo() ? EstiloFila.ALERTA : EstiloFila.NORMAL,
                    e.codigo(), e.descripcion(), e.categoria(), e.unidad(),
                    e.activo() ? "Activo" : "Inactivo",
                    e.stockActual(), BigDecimal.valueOf(e.stockMinimo()), e.costoPromedio(), e.valorTotal()));
            valorTotal = valorTotal.add(e.valorTotal());
            if (e.bajoMinimo()) {
                bajoMinimo++;
            }
        }
        valorTotal = escala2(valorTotal);
        filas.add(fila(EstiloFila.TOTAL, "Total general", existencias.size() + " productos",
                null, null, null, null, null, null, valorTotal));

        List<String> notas = new ArrayList<>();
        notas.add("Valorizado a costo promedio ponderado.");
        if (bajoMinimo > 0) {
            notas.add("Las filas resaltadas en rojo están en su stock mínimo o por debajo ("
                    + bajoMinimo + (bajoMinimo == 1 ? " producto)." : " productos)."));
        }

        LocalDate hoy = LocalDate.now();
        return new Reporte(
                "Existencias valorizadas",
                "existencias_" + hoy,
                List.of(new Dato("Empresa", empresa),
                        new Dato("Fecha de corte", FECHA.format(hoy)),
                        new Dato("Categoría", categoria),
                        new Dato("Valor total", "S/ " + valorTotal.toPlainString())),
                List.of(),
                List.of(new Columna("Código", TipoDato.TEXTO, 1.4f),
                        new Columna("Descripción", TipoDato.TEXTO, 3.2f),
                        new Columna("Categoría", TipoDato.TEXTO, 1.8f),
                        new Columna("Unidad", TipoDato.TEXTO, 1.1f),
                        new Columna("Estado", TipoDato.TEXTO, 1.0f),
                        new Columna("Stock", TipoDato.CANTIDAD, 1.1f),
                        new Columna("Stock mínimo", TipoDato.CANTIDAD, 1.1f),
                        new Columna("Costo promedio", TipoDato.COSTO, 1.5f),
                        new Columna("Valor total", TipoDato.MONEDA, 1.6f)),
                filas,
                notas,
                false);
    }

    // ------------------------------------------------------------------ Movimientos

    @Override
    public Reporte movimientos(LocalDate fechaDesde, LocalDate fechaHasta, TipoMovimiento tipo,
                               EstadoMovimiento estado, Long proveedorId, MotivoMovimiento motivo,
                               AgrupacionMovimientos agrupacion) {
        LocalDate hasta = fechaHasta != null ? fechaHasta : LocalDate.now();
        LocalDate desde = fechaDesde != null ? fechaDesde : hasta.withDayOfMonth(1);
        validarRango(desde, hasta);
        AgrupacionMovimientos modo = agrupacion != null ? agrupacion : AgrupacionMovimientos.NINGUNA;
        TipoMovimiento tipoEfectivo = tipoSegunAgrupacion(modo, tipo);

        String proveedor = null;
        if (proveedorId != null) {
            proveedor = proveedorRepository.findById(proveedorId)
                    .map(Proveedor::getRazonSocial)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Proveedor no encontrado con id " + proveedorId));
        }

        List<Movimiento> movimientos = movimientoRepository.buscarParaReporte(
                desde, hasta, tipoEfectivo, estado, motivo, proveedorId);
        if (movimientos.isEmpty()) {
            throw new ResourceNotFoundException(SIN_DATOS);
        }
        Map<Long, BigDecimal> montos = montos(movimientos);

        List<Fila> filas = switch (modo) {
            case NINGUNA -> filasConTotalPorTipo(movimientos, montos);
            case PROVEEDOR -> filasAgrupadas(movimientos, montos,
                    m -> m.getProveedor() != null ? m.getProveedor().getRazonSocial() : "Sin proveedor");
            case MOTIVO -> filasAgrupadas(movimientos, montos, m -> motivoLabel(m.getMotivo()));
        };

        String titulo = switch (modo) {
            case NINGUNA -> "Reporte de movimientos";
            case PROVEEDOR -> "Ingresos por proveedor";
            case MOTIVO -> "Salidas por motivo";
        };
        String prefijoArchivo = switch (modo) {
            case NINGUNA -> "movimientos";
            case PROVEEDOR -> "ingresos-por-proveedor";
            case MOTIVO -> "salidas-por-motivo";
        };

        List<Dato> cabecera = new ArrayList<>();
        cabecera.add(new Dato("Empresa", empresa));
        cabecera.add(new Dato("Periodo", FECHA.format(desde) + " al " + FECHA.format(hasta)));
        if (modo == AgrupacionMovimientos.NINGUNA) {
            cabecera.add(new Dato("Tipo", tipoEfectivo != null ? tipoLabel(tipoEfectivo) : "Todos"));
        }
        cabecera.add(new Dato("Estado", estado != null ? estadoLabel(estado) : "Todos"));
        if (proveedor != null) {
            cabecera.add(new Dato("Proveedor", proveedor));
        }
        if (motivo != null) {
            cabecera.add(new Dato("Motivo", motivoLabel(motivo)));
        }
        cabecera.add(new Dato("Movimientos", String.valueOf(movimientos.size())));

        List<String> notas = new ArrayList<>();
        notas.add("Monto: cantidad por costo unitario de cada producto del movimiento. "
                + "En las salidas se usa el costo promedio vigente al registrarlas.");
        long anulados = movimientos.stream()
                .filter(m -> m.getEstado() == EstadoMovimiento.ANULADO).count();
        if (anulados > 0) {
            notas.add("Los movimientos anulados (" + anulados
                    + ") se muestran en gris y no suman en los subtotales ni en los totales.");
        }

        return new Reporte(
                titulo,
                prefijoArchivo + "_" + desde + "_" + hasta,
                cabecera,
                List.of(),
                List.of(new Columna("Fecha", TipoDato.FECHA, 1.3f),
                        new Columna("N.°", TipoDato.TEXTO, 0.8f),
                        new Columna("Tipo", TipoDato.TEXTO, 1.3f),
                        new Columna("Motivo", TipoDato.TEXTO, 1.6f),
                        new Columna("Documento", TipoDato.TEXTO, 2.4f),
                        new Columna("Proveedor / destino", TipoDato.TEXTO, 3.4f),
                        new Columna("Estado", TipoDato.TEXTO, 1.3f),
                        new Columna("Monto", TipoDato.MONEDA, 1.6f)),
                filas,
                notas,
                false);
    }

    private TipoMovimiento tipoSegunAgrupacion(AgrupacionMovimientos modo, TipoMovimiento tipo) {
        TipoMovimiento requerido = switch (modo) {
            case NINGUNA -> null;
            case PROVEEDOR -> TipoMovimiento.INGRESO;
            case MOTIVO -> TipoMovimiento.SALIDA;
        };
        if (requerido == null) {
            return tipo;
        }
        if (tipo != null && tipo != requerido) {
            throw new ValidationException("Validación incorrecta", Map.of("tipo",
                    modo == AgrupacionMovimientos.PROVEEDOR
                            ? "El reporte por proveedor solo incluye ingresos"
                            : "El reporte por motivo solo incluye salidas"));
        }
        return requerido;
    }

    private Map<Long, BigDecimal> montos(List<Movimiento> movimientos) {
        List<Long> ids = movimientos.stream().map(Movimiento::getId).toList();
        Map<Long, BigDecimal> montos = new HashMap<>();
        for (Object[] par : movimientoRepository.sumarMontos(ids)) {
            montos.put((Long) par[0], escala2((BigDecimal) par[1]));
        }
        return montos;
    }

    private List<Fila> filasConTotalPorTipo(List<Movimiento> movimientos, Map<Long, BigDecimal> montos) {
        List<Fila> filas = new ArrayList<>();
        Map<TipoMovimiento, BigDecimal> totales = new EnumMap<>(TipoMovimiento.class);
        Map<TipoMovimiento, Integer> cantidades = new EnumMap<>(TipoMovimiento.class);
        for (Movimiento m : movimientos) {
            BigDecimal monto = montos.getOrDefault(m.getId(), BigDecimal.ZERO);
            filas.add(filaMovimiento(m, monto));
            if (m.getEstado() != EstadoMovimiento.ANULADO) {
                totales.merge(m.getTipo(), monto, BigDecimal::add);
                cantidades.merge(m.getTipo(), 1, Integer::sum);
            }
        }
        // Sumar ingresos y salidas juntos no tiene sentido: se totaliza cada tipo por separado.
        totales.forEach((tipo, total) -> filas.add(fila(EstiloFila.TOTAL,
                null, null, null, null, null,
                totalTipoLabel(tipo) + " (" + cantidades.get(tipo) + ")",
                null, escala2(total))));
        return filas;
    }

    private List<Fila> filasAgrupadas(List<Movimiento> movimientos, Map<Long, BigDecimal> montos,
                                      Function<Movimiento, String> clave) {
        // TreeMap: los grupos salen en orden alfabético; dentro de cada uno se mantiene el orden por fecha.
        Map<String, List<Movimiento>> grupos = new TreeMap<>();
        for (Movimiento m : movimientos) {
            grupos.computeIfAbsent(clave.apply(m), k -> new ArrayList<>()).add(m);
        }
        List<Fila> filas = new ArrayList<>();
        BigDecimal totalGeneral = BigDecimal.ZERO;
        int cantidadGeneral = 0;
        for (Map.Entry<String, List<Movimiento>> grupo : grupos.entrySet()) {
            BigDecimal subtotal = BigDecimal.ZERO;
            int cantidad = 0;
            for (Movimiento m : grupo.getValue()) {
                BigDecimal monto = montos.getOrDefault(m.getId(), BigDecimal.ZERO);
                filas.add(filaMovimiento(m, monto));
                if (m.getEstado() != EstadoMovimiento.ANULADO) {
                    subtotal = subtotal.add(monto);
                    cantidad++;
                }
            }
            filas.add(fila(EstiloFila.SUBTOTAL, null, null, null, null, null,
                    "Subtotal " + grupo.getKey() + " (" + cantidad + ")", null, escala2(subtotal)));
            totalGeneral = totalGeneral.add(subtotal);
            cantidadGeneral += cantidad;
        }
        filas.add(fila(EstiloFila.TOTAL, null, null, null, null, null,
                "Total general (" + cantidadGeneral + ")", null, escala2(totalGeneral)));
        return filas;
    }

    private Fila filaMovimiento(Movimiento m, BigDecimal monto) {
        String contraparte = switch (m.getTipo()) {
            case INGRESO -> m.getProveedor() != null ? m.getProveedor().getRazonSocial() : "";
            case SALIDA -> m.getDestino() != null ? m.getDestino() : "";
            case SALDO_INICIAL -> "Inventario inicial";
        };
        return fila(m.getEstado() == EstadoMovimiento.ANULADO ? EstiloFila.ANULADA : EstiloFila.NORMAL,
                m.getFecha(), String.valueOf(m.getId()), tipoLabel(m.getTipo()),
                motivoLabel(m.getMotivo()), documento(m), contraparte,
                estadoLabel(m.getEstado()), monto);
    }

    private String documento(Movimiento m) {
        if (m.getTipoDocumento() == null) {
            return "";
        }
        String tipo = m.getTipoDocumento() == TipoDocumento.FACTURA ? "Factura" : "Guía de remisión";
        return m.getNumeroDocumento() != null ? tipo + " " + m.getNumeroDocumento() : tipo;
    }

    // ------------------------------------------------------------------ Kardex

    @Override
    public Reporte kardex(Long productoId, LocalDate fechaDesde, LocalDate fechaHasta) {
        KardexResponse k = kardexService.generar(productoId, fechaDesde, fechaHasta);
        if (k.saldoAnterior() == null && k.lineas().isEmpty()) {
            throw new ResourceNotFoundException(SIN_DATOS);
        }

        List<Fila> filas = new ArrayList<>();
        if (k.saldoAnterior() != null) {
            filas.add(filaKardex(k.saldoAnterior(), EstiloFila.DESTACADA));
        }
        for (KardexLineaResponse linea : k.lineas()) {
            EstiloFila estilo = linea.reversion() ? EstiloFila.REVERSION
                    : linea.estado() == EstadoMovimiento.ANULADO ? EstiloFila.ANULADA
                    : EstiloFila.NORMAL;
            filas.add(filaKardex(linea, estilo));
        }
        filas.add(fila(EstiloFila.TOTAL, null, null, null, null, null, "Totales del periodo",
                k.totalEntradasCantidad(), null, k.totalEntradasCosto(),
                k.totalSalidasCantidad(), null, k.totalSalidasCosto(),
                k.saldoFinalCantidad(), k.saldoFinalCostoUnitario(), k.saldoFinalCostoTotal()));

        boolean hayAnulados = k.lineas().stream().anyMatch(KardexLineaResponse::reversion);
        List<String> notas = new ArrayList<>();
        notas.add("Registro del inventario permanente valorizado - Formato 13.1 (SUNAT).");
        if (hayAnulados) {
            notas.add("Las filas en ámbar son reversiones por anulación (operación 99); "
                    + "los movimientos anulados se muestran en gris.");
        }

        return new Reporte(
                "Kardex valorizado - " + k.codigoExistencia(),
                "kardex_" + k.codigoExistencia().replaceAll("[^A-Za-z0-9_-]", "_")
                        + "_" + k.fechaDesde() + "_" + k.fechaHasta(),
                List.of(new Dato("Periodo", FECHA.format(k.fechaDesde()) + " al " + FECHA.format(k.fechaHasta())),
                        new Dato("RUC", k.ruc()),
                        new Dato("Razón social", k.razonSocial()),
                        new Dato("Establecimiento", k.establecimiento()),
                        new Dato("Código de la existencia", k.codigoExistencia()),
                        new Dato("Tipo (Tabla 5)", k.tipoExistencia()),
                        new Dato("Descripción", k.descripcion()),
                        new Dato("Unidad de medida", k.unidadMedida()),
                        new Dato("Método de valuación", k.metodoValuacion())),
                List.of(new Grupo("Documento", 4), new Grupo("Operación", 2),
                        new Grupo("Entradas", 3), new Grupo("Salidas", 3), new Grupo("Saldo final", 3)),
                List.of(new Columna("Fecha", TipoDato.FECHA, 1.5f),
                        new Columna("Tipo (Tabla 10)", TipoDato.TEXTO, 1f),
                        new Columna("Serie", TipoDato.TEXTO, 0.9f),
                        new Columna("Número", TipoDato.TEXTO, 1.4f),
                        new Columna("Tipo (Tabla 12)", TipoDato.TEXTO, 2f),
                        new Columna("Detalle", TipoDato.TEXTO, 3.2f),
                        new Columna("Cantidad", TipoDato.CANTIDAD, 1.2f),
                        new Columna("Costo unitario", TipoDato.COSTO, 1.5f),
                        new Columna("Costo total", TipoDato.MONEDA, 1.6f),
                        new Columna("Cantidad", TipoDato.CANTIDAD, 1.2f),
                        new Columna("Costo unitario", TipoDato.COSTO, 1.5f),
                        new Columna("Costo total", TipoDato.MONEDA, 1.6f),
                        new Columna("Cantidad", TipoDato.CANTIDAD, 1.2f),
                        new Columna("Costo unitario", TipoDato.COSTO, 1.5f),
                        new Columna("Costo total", TipoDato.MONEDA, 1.6f)),
                filas,
                notas,
                true);
    }

    private Fila filaKardex(KardexLineaResponse l, EstiloFila estilo) {
        String detalle = estilo == EstiloFila.ANULADA ? l.detalle() + " (anulado)" : l.detalle();
        return fila(estilo, l.fecha(), l.tipoDocumento(), l.serie(), l.numero(),
                l.tipoOperacion() + " - " + l.tipoOperacionDescripcion(), detalle,
                l.entradaCantidad(), l.entradaCostoUnitario(), l.entradaCostoTotal(),
                l.salidaCantidad(), l.salidaCostoUnitario(), l.salidaCostoTotal(),
                l.saldoCantidad(), l.saldoCostoUnitario(), l.saldoCostoTotal());
    }

    // ------------------------------------------------------------------ Utilidades

    private static Fila fila(EstiloFila estilo, Object... celdas) {
        return new Fila(Arrays.asList(celdas), estilo);
    }

    private static BigDecimal escala2(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    private static void validarRango(LocalDate desde, LocalDate hasta) {
        if (desde.isAfter(hasta)) {
            throw new ValidationException("Validación incorrecta",
                    Map.of("fechaDesde", "La fecha desde no puede ser posterior a la fecha hasta"));
        }
    }

    static String tipoLabel(TipoMovimiento tipo) {
        return switch (tipo) {
            case SALDO_INICIAL -> "Saldo inicial";
            case INGRESO -> "Ingreso";
            case SALIDA -> "Salida";
        };
    }

    private static String totalTipoLabel(TipoMovimiento tipo) {
        return switch (tipo) {
            case SALDO_INICIAL -> "Total saldo inicial";
            case INGRESO -> "Total ingresos";
            case SALIDA -> "Total salidas";
        };
    }

    static String motivoLabel(MotivoMovimiento motivo) {
        if (motivo == null) {
            return "";
        }
        return switch (motivo) {
            case SALDO_INICIAL -> "Saldo inicial";
            case COMPRA -> "Compra";
            case DEVOLUCION -> "Devolución";
            case DESPACHO_OBRA -> "Despacho a obra";
            case CONSUMO_INTERNO -> "Consumo interno";
            case MERMA -> "Merma";
        };
    }

    private static String estadoLabel(EstadoMovimiento estado) {
        return estado == EstadoMovimiento.ANULADO ? "Anulado" : "Registrado";
    }
}
