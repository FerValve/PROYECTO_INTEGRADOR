package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.response.KardexLineaResponse;
import com.aisa.almacenapi.dto.response.KardexResponse;
import com.aisa.almacenapi.entity.Movimiento;
import com.aisa.almacenapi.entity.MovimientoDetalle;
import com.aisa.almacenapi.entity.Producto;
import com.aisa.almacenapi.entity.Proveedor;
import com.aisa.almacenapi.entity.UnidadMedida;
import com.aisa.almacenapi.entity.enums.EstadoMovimiento;
import com.aisa.almacenapi.entity.enums.MotivoMovimiento;
import com.aisa.almacenapi.entity.enums.TipoDocumento;
import com.aisa.almacenapi.entity.enums.TipoMovimiento;
import com.aisa.almacenapi.exception.ResourceNotFoundException;
import com.aisa.almacenapi.exception.ValidationException;
import com.aisa.almacenapi.repository.MovimientoRepository;
import com.aisa.almacenapi.repository.ProductoRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Kardex valorizado a costo promedio (Formato 13.1 de la SUNAT).
 *
 * <p>No recalcula saldos: cada línea de movimiento ya guarda el saldo en cantidad y el costo
 * promedio resultantes al momento de grabarse. Una anulación no borra la línea original:
 * se muestra como una línea de reversión en la fecha de la anulación, con el saldo que dejó.
 */
@Service
@Transactional(readOnly = true)
public class KardexServiceImpl implements KardexService {

    private static final int ESCALA_CANTIDAD = 3;
    private static final int ESCALA_COSTO_UNITARIO = 4;
    private static final int ESCALA_TOTAL = 2;
    private static final BigDecimal CERO = BigDecimal.ZERO;
    private static final String METODO_VALUACION = "Promedio ponderado";
    private static final String OPERACION_SALDO_INICIAL = MotivoMovimiento.SALDO_INICIAL.getCodigoSunat();
    private static final String OPERACION_OTROS = "99";
    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Orden real en que ocurrieron los hechos: registro de cada movimiento y de cada anulación. */
    private static final Comparator<Evento> ORDEN_CRONOLOGICO = Comparator
            .comparing(Evento::momento)
            .thenComparing(evento -> evento.detalle().getMovimiento().getId())
            .thenComparing(Evento::reversion);

    private final ProductoRepository productoRepository;
    private final MovimientoRepository movimientoRepository;
    private final String ruc;
    private final String razonSocial;
    private final String establecimiento;
    private final String tipoExistencia;

    public KardexServiceImpl(ProductoRepository productoRepository,
                             MovimientoRepository movimientoRepository,
                             @Value("${app.empresa.ruc:20408771774}") String ruc,
                             @Value("${app.empresa.razon-social:ATLANTIC INTERNATIONAL SUD AMERICA E.I.R.L.}")
                             String razonSocial,
                             @Value("${app.empresa.establecimiento:Almacén Puerto Masusa}") String establecimiento,
                             @Value("${app.kardex.tipo-existencia:05 - Suministros diversos}") String tipoExistencia) {
        this.productoRepository = productoRepository;
        this.movimientoRepository = movimientoRepository;
        this.ruc = ruc;
        this.razonSocial = razonSocial;
        this.establecimiento = establecimiento;
        this.tipoExistencia = tipoExistencia;
    }

    @Override
    public KardexResponse generar(Long productoId, LocalDate fechaDesde, LocalDate fechaHasta) {
        LocalDate hoy = LocalDate.now();
        LocalDate desde = fechaDesde != null ? fechaDesde : hoy.withDayOfMonth(1);
        LocalDate hasta = fechaHasta != null ? fechaHasta : hoy;
        if (productoId == null) {
            throw new ValidationException("Validación incorrecta",
                    Map.of("productoId", "El producto es obligatorio"));
        }
        if (desde.isAfter(hasta)) {
            throw new ValidationException("Validación incorrecta",
                    Map.of("fechaDesde", "La fecha desde no puede ser posterior a la fecha hasta"));
        }

        Producto producto = productoRepository.findById(productoId)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con id " + productoId));

        List<Evento> eventos = new ArrayList<>();
        for (MovimientoDetalle detalle : movimientoRepository.findDetallesKardex(productoId)) {
            Movimiento movimiento = detalle.getMovimiento();
            LocalDateTime registrado = movimiento.getCreatedAt() != null
                    ? movimiento.getCreatedAt()
                    : movimiento.getFecha().atStartOfDay();
            eventos.add(new Evento(detalle, false, movimiento.getFecha(), registrado));

            if (movimiento.getEstado() == EstadoMovimiento.ANULADO
                    && movimiento.getAnuladoAt() != null
                    && detalle.getSaldoAnuladoCantidad() != null) {
                eventos.add(new Evento(detalle, true,
                        movimiento.getAnuladoAt().toLocalDate(), movimiento.getAnuladoAt()));
            }
        }
        eventos.sort(ORDEN_CRONOLOGICO);

        KardexLineaResponse saldoAnterior = null;
        List<KardexLineaResponse> lineas = new ArrayList<>();
        for (Evento evento : eventos) {
            if (evento.fecha().isBefore(desde)) {
                saldoAnterior = lineaSaldoAnterior(desde, evento);
            } else if (!evento.fecha().isAfter(hasta)) {
                lineas.add(evento.reversion() ? lineaReversion(evento) : lineaMovimiento(evento));
            }
        }

        KardexLineaResponse ultima = !lineas.isEmpty() ? lineas.get(lineas.size() - 1) : saldoAnterior;
        BigDecimal saldoCantidad = ultima != null ? ultima.saldoCantidad() : cantidad(CERO);
        BigDecimal saldoCostoUnitario = ultima != null ? ultima.saldoCostoUnitario() : costoUnitario(CERO);
        BigDecimal saldoCostoTotal = ultima != null ? ultima.saldoCostoTotal() : total(CERO);

        return new KardexResponse(
                desde,
                hasta,
                ruc,
                razonSocial,
                establecimiento,
                producto.getId(),
                producto.getCodigo(),
                tipoExistencia,
                producto.getDescripcion(),
                unidad(producto.getUnidadMedida()),
                METODO_VALUACION,
                saldoAnterior,
                lineas,
                cantidad(sumar(lineas, KardexLineaResponse::entradaCantidad)),
                total(sumar(lineas, KardexLineaResponse::entradaCostoTotal)),
                cantidad(sumar(lineas, KardexLineaResponse::salidaCantidad)),
                total(sumar(lineas, KardexLineaResponse::salidaCostoTotal)),
                saldoCantidad,
                saldoCostoUnitario,
                saldoCostoTotal
        );
    }

    private KardexLineaResponse lineaMovimiento(Evento evento) {
        MovimientoDetalle detalle = evento.detalle();
        Movimiento movimiento = detalle.getMovimiento();
        boolean esEntrada = movimiento.getTipo() != TipoMovimiento.SALIDA;
        Documento documento = documento(movimiento);
        MotivoMovimiento motivo = movimiento.getMotivo();

        return linea(
                movimiento.getId(),
                movimiento.getFecha(),
                documento,
                motivo.getCodigoSunat(),
                motivo.getDescripcionSunat(),
                detalleMovimiento(movimiento),
                movimiento.getEstado(),
                false,
                esEntrada,
                detalle.getCantidad(),
                detalle.getCostoUnitario(),
                detalle.getSubtotal(),
                detalle.getSaldoCantidad(),
                detalle.getSaldoCostoPromedio());
    }

    /** La anulación revierte el movimiento: un ingreso anulado sale y una salida anulada vuelve a entrar. */
    private KardexLineaResponse lineaReversion(Evento evento) {
        MovimientoDetalle detalle = evento.detalle();
        Movimiento movimiento = detalle.getMovimiento();
        boolean esEntrada = movimiento.getTipo() == TipoMovimiento.SALIDA;
        String motivo = movimiento.getMotivoAnulacion() != null ? ": " + movimiento.getMotivoAnulacion() : "";

        return linea(
                movimiento.getId(),
                evento.fecha(),
                new Documento(TipoDocumento.CODIGO_OTROS, TipoDocumento.DESCRIPCION_OTROS,
                        "AN", correlativo(movimiento.getId())),
                OPERACION_OTROS,
                "Otros (anulación)",
                "Anulación del movimiento N.° " + movimiento.getId() + motivo,
                EstadoMovimiento.ANULADO,
                true,
                esEntrada,
                detalle.getCantidad(),
                detalle.getCostoUnitario(),
                detalle.getSubtotal(),
                detalle.getSaldoAnuladoCantidad(),
                detalle.getSaldoAnuladoCostoPromedio());
    }

    private KardexLineaResponse lineaSaldoAnterior(LocalDate desde, Evento evento) {
        MovimientoDetalle detalle = evento.detalle();
        BigDecimal saldoCantidad = evento.reversion() ? detalle.getSaldoAnuladoCantidad() : detalle.getSaldoCantidad();
        BigDecimal saldoCosto = evento.reversion()
                ? detalle.getSaldoAnuladoCostoPromedio()
                : detalle.getSaldoCostoPromedio();
        return new KardexLineaResponse(
                null,
                desde,
                TipoDocumento.CODIGO_OTROS,
                TipoDocumento.DESCRIPCION_OTROS,
                null,
                null,
                OPERACION_SALDO_INICIAL,
                "Saldo inicial del periodo",
                "Saldo anterior al " + desde.format(FORMATO_FECHA),
                null,
                false,
                null, null, null,
                null, null, null,
                cantidad(saldoCantidad),
                costoUnitario(saldoCosto),
                total(saldoCantidad.multiply(saldoCosto)));
    }

    private KardexLineaResponse linea(Long movimientoId, LocalDate fecha, Documento documento,
                                      String tipoOperacion, String tipoOperacionDescripcion,
                                      String descripcion, EstadoMovimiento estado, boolean reversion,
                                      boolean esEntrada, BigDecimal cantidad, BigDecimal costoUnitario,
                                      BigDecimal costoTotal, BigDecimal saldoCantidad, BigDecimal saldoCosto) {
        BigDecimal cant = cantidad(cantidad);
        BigDecimal cu = costoUnitario(costoUnitario);
        BigDecimal ct = total(costoTotal != null ? costoTotal : cantidad.multiply(costoUnitario));
        return new KardexLineaResponse(
                movimientoId,
                fecha,
                documento.tipo(),
                documento.descripcion(),
                documento.serie(),
                documento.numero(),
                tipoOperacion,
                tipoOperacionDescripcion,
                descripcion,
                estado,
                reversion,
                esEntrada ? cant : null,
                esEntrada ? cu : null,
                esEntrada ? ct : null,
                esEntrada ? null : cant,
                esEntrada ? null : cu,
                esEntrada ? null : ct,
                cantidad(saldoCantidad),
                costoUnitario(saldoCosto),
                total(saldoCantidad.multiply(saldoCosto)));
    }

    /**
     * Ingresos: el comprobante del proveedor, separado en serie y número ("F001-00001234").
     * Saldo inicial y salidas no tienen comprobante: se usa el tipo "00 Otros" con un número
     * interno basado en el número del movimiento (SI = saldo inicial, NS = nota de salida).
     */
    private Documento documento(Movimiento movimiento) {
        TipoDocumento tipo = movimiento.getTipoDocumento();
        if (tipo != null) {
            String numeroCompleto = movimiento.getNumeroDocumento();
            String serie = null;
            String numero = numeroCompleto;
            if (numeroCompleto != null && numeroCompleto.contains("-")) {
                int guion = numeroCompleto.indexOf('-');
                serie = numeroCompleto.substring(0, guion).trim();
                numero = numeroCompleto.substring(guion + 1).trim();
            }
            return new Documento(tipo.getCodigoSunat(), tipo.getDescripcionSunat(), serie, numero);
        }
        String serie = movimiento.getTipo() == TipoMovimiento.SALDO_INICIAL ? "SI" : "NS";
        return new Documento(TipoDocumento.CODIGO_OTROS, TipoDocumento.DESCRIPCION_OTROS,
                serie, correlativo(movimiento.getId()));
    }

    private String detalleMovimiento(Movimiento movimiento) {
        return switch (movimiento.getTipo()) {
            case SALDO_INICIAL -> "Saldo inicial del inventario";
            case INGRESO -> {
                Proveedor proveedor = movimiento.getProveedor();
                yield proveedor != null ? "Ingreso de " + proveedor.getRazonSocial() : "Ingreso";
            }
            case SALIDA -> movimiento.getDestino() != null ? "Salida a " + movimiento.getDestino() : "Salida";
        };
    }

    private String unidad(UnidadMedida unidadMedida) {
        if (unidadMedida == null) {
            return null;
        }
        String abreviatura = unidadMedida.getAbreviatura();
        return abreviatura != null && !abreviatura.isBlank()
                ? unidadMedida.getNombre() + " (" + abreviatura + ")"
                : unidadMedida.getNombre();
    }

    private static String correlativo(Long id) {
        return id != null ? String.format("%08d", id) : null;
    }

    private static BigDecimal sumar(List<KardexLineaResponse> lineas,
                                    java.util.function.Function<KardexLineaResponse, BigDecimal> campo) {
        return lineas.stream()
                .map(campo)
                .filter(java.util.Objects::nonNull)
                .reduce(CERO, BigDecimal::add);
    }

    private static BigDecimal cantidad(BigDecimal valor) {
        return (valor != null ? valor : CERO).setScale(ESCALA_CANTIDAD, RoundingMode.HALF_UP);
    }

    private static BigDecimal costoUnitario(BigDecimal valor) {
        return (valor != null ? valor : CERO).setScale(ESCALA_COSTO_UNITARIO, RoundingMode.HALF_UP);
    }

    private static BigDecimal total(BigDecimal valor) {
        return (valor != null ? valor : CERO).setScale(ESCALA_TOTAL, RoundingMode.HALF_UP);
    }

    private record Evento(MovimientoDetalle detalle, boolean reversion, LocalDate fecha, LocalDateTime momento) {
    }

    private record Documento(String tipo, String descripcion, String serie, String numero) {
    }
}
