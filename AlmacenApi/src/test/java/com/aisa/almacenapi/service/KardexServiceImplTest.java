package com.aisa.almacenapi.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/**
 * HU-11 · Kardex valorizado a costo promedio.
 *
 * <p>Escenario (mismos datos que HU-07 y HU-08): saldo inicial de 10 u a S/ 100 el 01/12,
 * ingreso de 10 u a S/ 120 el 02/12 (costo promedio S/ 110) y salida de 5 u el 03/12.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class KardexServiceImplTest {

    private static final LocalDate DIA_1 = LocalDate.of(2026, 12, 1);
    private static final LocalDate DIA_2 = LocalDate.of(2026, 12, 2);
    private static final LocalDate DIA_3 = LocalDate.of(2026, 12, 3);
    private static final LocalDate DIA_4 = LocalDate.of(2026, 12, 4);
    private static final LocalDate FIN_MES = LocalDate.of(2026, 12, 31);

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private MovimientoRepository movimientoRepository;

    private KardexServiceImpl kardexService;
    private Producto producto;
    private MovimientoDetalle saldoInicial;
    private MovimientoDetalle ingreso;
    private MovimientoDetalle salida;

    @BeforeEach
    void setUp() {
        kardexService = new KardexServiceImpl(productoRepository, movimientoRepository,
                "20408771774", "ATLANTIC INTERNATIONAL SUD AMERICA E.I.R.L.",
                "Almacén Puerto Masusa", "05 - Suministros diversos");

        producto = Producto.builder()
                .id(1L)
                .codigo("PLA-001")
                .descripcion("Plancha de acero naval 1/4\"")
                .unidadMedida(UnidadMedida.builder().id(1L).nombre("Plancha").abreviatura("PL").build())
                .stockMinimo(2)
                .stockActual(new BigDecimal("15.000"))
                .costoPromedio(new BigDecimal("110.0000"))
                .activo(true)
                .build();
        when(productoRepository.findById(1L)).thenReturn(Optional.of(producto));

        Movimiento movSaldoInicial = movimiento(1L, TipoMovimiento.SALDO_INICIAL, MotivoMovimiento.SALDO_INICIAL,
                DIA_1, null, null);
        saldoInicial = detalle(movSaldoInicial, "10.000", "100.0000", "1000.0000", "10.000", "100.0000");

        Movimiento movIngreso = movimiento(2L, TipoMovimiento.INGRESO, MotivoMovimiento.COMPRA,
                DIA_2, TipoDocumento.FACTURA, "F001-00001234");
        movIngreso.setProveedor(Proveedor.builder().id(1L).razonSocial("Aceros del Oriente S.A.C.").build());
        ingreso = detalle(movIngreso, "10.000", "120.0000", "1200.0000", "20.000", "110.0000");

        Movimiento movSalida = movimiento(3L, TipoMovimiento.SALIDA, MotivoMovimiento.DESPACHO_OBRA,
                DIA_3, null, null);
        movSalida.setDestino("Obra: Chata fluvial 01");
        salida = detalle(movSalida, "5.000", "110.0000", "550.0000", "15.000", "110.0000");

        when(movimientoRepository.findDetallesKardex(1L)).thenReturn(List.of(saldoInicial, ingreso, salida));
    }

    // Criterio 1
    @Test
    void kardexMuestraLasLineasEnOrdenConSaldosValorizados() {
        KardexResponse kardex = kardexService.generar(1L, DIA_1, FIN_MES);

        assertThat(kardex.lineas()).hasSize(3);
        assertThat(kardex.lineas()).extracting(KardexLineaResponse::fecha).containsExactly(DIA_1, DIA_2, DIA_3);
        assertThat(kardex.lineas()).extracting(KardexLineaResponse::saldoCantidad)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("10"), new BigDecimal("20"), new BigDecimal("15"));
        assertThat(kardex.lineas()).extracting(KardexLineaResponse::saldoCostoTotal)
                .containsExactly(new BigDecimal("1000.00"), new BigDecimal("2200.00"), new BigDecimal("1650.00"));

        KardexLineaResponse lineaSalida = kardex.lineas().get(2);
        assertThat(lineaSalida.entradaCantidad()).isNull();
        assertThat(lineaSalida.salidaCantidad()).isEqualByComparingTo("5");
        assertThat(lineaSalida.salidaCostoUnitario()).isEqualByComparingTo("110");
        assertThat(lineaSalida.salidaCostoTotal()).isEqualByComparingTo("550.00");

        assertThat(kardex.totalEntradasCantidad()).isEqualByComparingTo("20");
        assertThat(kardex.totalEntradasCosto()).isEqualByComparingTo("2200.00");
        assertThat(kardex.totalSalidasCantidad()).isEqualByComparingTo("5");
        assertThat(kardex.totalSalidasCosto()).isEqualByComparingTo("550.00");
        assertThat(kardex.saldoFinalCantidad()).isEqualByComparingTo("15");
        assertThat(kardex.saldoFinalCostoTotal()).isEqualByComparingTo("1650.00");
        assertThat(kardex.saldoAnterior()).isNull();
    }

    // Criterio 2
    @Test
    void kardexIniciaConElSaldoAnteriorCuandoHayMovimientosPrevios() {
        KardexResponse kardex = kardexService.generar(1L, DIA_2, FIN_MES);

        assertThat(kardex.saldoAnterior()).isNotNull();
        assertThat(kardex.saldoAnterior().fecha()).isEqualTo(DIA_2);
        assertThat(kardex.saldoAnterior().saldoCantidad()).isEqualByComparingTo("10");
        assertThat(kardex.saldoAnterior().saldoCostoTotal()).isEqualByComparingTo("1000.00");
        assertThat(kardex.saldoAnterior().tipoOperacion()).isEqualTo("16");
        assertThat(kardex.lineas()).hasSize(2);
        assertThat(kardex.totalEntradasCantidad()).isEqualByComparingTo("10");
        assertThat(kardex.saldoFinalCostoTotal()).isEqualByComparingTo("1650.00");
    }

    // Criterio 3
    @Test
    void ingresoAnuladoApareceConSuLineaDeReversionYCuadraConElStock() {
        // Anular el ingreso de 10 u a S/ 120 con stock 15 a S/ 110 deja 5 u a S/ 90.
        Movimiento movIngreso = ingreso.getMovimiento();
        movIngreso.setEstado(EstadoMovimiento.ANULADO);
        movIngreso.setAnuladoAt(DIA_4.atTime(11, 0));
        movIngreso.setMotivoAnulacion("Factura registrada por error");
        ingreso.setSaldoAnuladoCantidad(new BigDecimal("5.000"));
        ingreso.setSaldoAnuladoCostoPromedio(new BigDecimal("90.0000"));
        producto.setStockActual(new BigDecimal("5.000"));
        producto.setCostoPromedio(new BigDecimal("90.0000"));

        KardexResponse kardex = kardexService.generar(1L, DIA_1, FIN_MES);

        assertThat(kardex.lineas()).hasSize(4);
        KardexLineaResponse original = kardex.lineas().get(1);
        assertThat(original.estado()).isEqualTo(EstadoMovimiento.ANULADO);
        assertThat(original.reversion()).isFalse();

        KardexLineaResponse reversion = kardex.lineas().get(3);
        assertThat(reversion.reversion()).isTrue();
        assertThat(reversion.fecha()).isEqualTo(DIA_4);
        assertThat(reversion.tipoOperacion()).isEqualTo("99");
        assertThat(reversion.detalle()).contains("Factura registrada por error");
        assertThat(reversion.entradaCantidad()).isNull();
        assertThat(reversion.salidaCantidad()).isEqualByComparingTo("10");
        assertThat(reversion.salidaCostoTotal()).isEqualByComparingTo("1200.00");
        assertThat(reversion.saldoCantidad()).isEqualByComparingTo("5");
        assertThat(reversion.saldoCostoTotal()).isEqualByComparingTo("450.00");

        assertThat(kardex.saldoFinalCantidad()).isEqualByComparingTo(producto.getStockActual());
        assertThat(kardex.saldoFinalCostoUnitario()).isEqualByComparingTo(producto.getCostoPromedio());
    }

    // Criterio 4
    @Test
    void cadaLineaTraeDocumentoYTipoDeOperacionSegunLaSunat() {
        KardexResponse kardex = kardexService.generar(1L, DIA_1, FIN_MES);

        assertThat(kardex.ruc()).isEqualTo("20408771774");
        assertThat(kardex.codigoExistencia()).isEqualTo("PLA-001");
        assertThat(kardex.unidadMedida()).isEqualTo("Plancha (PL)");
        assertThat(kardex.metodoValuacion()).isEqualTo("Promedio ponderado");

        KardexLineaResponse lineaSaldo = kardex.lineas().get(0);
        assertThat(lineaSaldo.tipoDocumento()).isEqualTo("00");
        assertThat(lineaSaldo.serie()).isEqualTo("SI");
        assertThat(lineaSaldo.tipoOperacion()).isEqualTo("16");

        KardexLineaResponse lineaIngreso = kardex.lineas().get(1);
        assertThat(lineaIngreso.tipoDocumento()).isEqualTo("01");
        assertThat(lineaIngreso.serie()).isEqualTo("F001");
        assertThat(lineaIngreso.numero()).isEqualTo("00001234");
        assertThat(lineaIngreso.tipoOperacion()).isEqualTo("02");

        KardexLineaResponse lineaSalida = kardex.lineas().get(2);
        assertThat(lineaSalida.tipoDocumento()).isEqualTo("00");
        assertThat(lineaSalida.serie()).isEqualTo("NS");
        assertThat(lineaSalida.numero()).isEqualTo("00000003");
        assertThat(lineaSalida.tipoOperacion()).isEqualTo("10");
    }

    // Criterio 5
    @Test
    void fechaDesdePosteriorAFechaHastaSeRechaza() {
        assertThatThrownBy(() -> kardexService.generar(1L, DIA_4, DIA_1))
                .isInstanceOf(ValidationException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors())
                        .containsKey("fechaDesde"));
        verify(movimientoRepository, never()).findDetallesKardex(anyLong());
    }

    @Test
    void productoInexistenteDevuelveNoEncontrado() {
        assertThatThrownBy(() -> kardexService.generar(99L, DIA_1, FIN_MES))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rangoSinMovimientosMantieneElSaldoAnterior() {
        KardexResponse kardex = kardexService.generar(1L, LocalDate.of(2026, 12, 10), FIN_MES);

        assertThat(kardex.lineas()).isEmpty();
        assertThat(kardex.saldoAnterior().saldoCantidad()).isEqualByComparingTo("15");
        assertThat(kardex.saldoFinalCantidad()).isEqualByComparingTo("15");
        assertThat(kardex.saldoFinalCostoTotal()).isEqualByComparingTo("1650.00");
    }

    private Movimiento movimiento(Long id, TipoMovimiento tipo, MotivoMovimiento motivo, LocalDate fecha,
                                  TipoDocumento tipoDocumento, String numeroDocumento) {
        return Movimiento.builder()
                .id(id)
                .tipo(tipo)
                .motivo(motivo)
                .fecha(fecha)
                .estado(EstadoMovimiento.REGISTRADO)
                .tipoDocumento(tipoDocumento)
                .numeroDocumento(numeroDocumento)
                .createdAt(LocalDateTime.of(fecha, java.time.LocalTime.of(9, 0)))
                .build();
    }

    private MovimientoDetalle detalle(Movimiento movimiento, String cantidad, String costoUnitario,
                                      String subtotal, String saldoCantidad, String saldoCosto) {
        MovimientoDetalle detalle = MovimientoDetalle.builder()
                .producto(producto)
                .cantidad(new BigDecimal(cantidad))
                .costoUnitario(new BigDecimal(costoUnitario))
                .subtotal(new BigDecimal(subtotal))
                .saldoCantidad(new BigDecimal(saldoCantidad))
                .saldoCostoPromedio(new BigDecimal(saldoCosto))
                .build();
        movimiento.agregarDetalle(detalle);
        return detalle;
    }

    // HU-11 C1 (caso literal del criterio): saldo inicial 10 u @ S/100, ingreso 10 u @ S/120,
    // salida 5 u => 3 líneas con saldos 10 u (S/1000.00), 20 u (S/2200.00), 15 u (S/1650.00).
    @Test
    void c1CasoLiteralSaldoInicialIngresoYSalida() {
        KardexResponse kardex = kardexService.generar(1L, DIA_1, FIN_MES);

        assertThat(kardex.lineas()).hasSize(3);

        KardexLineaResponse saldoInicial = kardex.lineas().get(0);
        assertThat(saldoInicial.detalle()).isEqualTo("Saldo inicial del inventario");
        assertThat(saldoInicial.entradaCantidad()).isEqualByComparingTo("10");
        assertThat(saldoInicial.entradaCostoUnitario()).isEqualByComparingTo("100");
        assertThat(saldoInicial.entradaCostoTotal()).isEqualByComparingTo("1000.00");
        assertThat(saldoInicial.saldoCantidad()).isEqualByComparingTo("10");
        assertThat(saldoInicial.saldoCostoTotal()).isEqualByComparingTo("1000.00");

        KardexLineaResponse ingresoLinea = kardex.lineas().get(1);
        assertThat(ingresoLinea.entradaCantidad()).isEqualByComparingTo("10");
        assertThat(ingresoLinea.entradaCostoUnitario()).isEqualByComparingTo("120");
        assertThat(ingresoLinea.entradaCostoTotal()).isEqualByComparingTo("1200.00");
        assertThat(ingresoLinea.saldoCantidad()).isEqualByComparingTo("20");
        assertThat(ingresoLinea.saldoCostoUnitario()).isEqualByComparingTo("110");
        assertThat(ingresoLinea.saldoCostoTotal()).isEqualByComparingTo("2200.00");

        KardexLineaResponse salidaLinea = kardex.lineas().get(2);
        assertThat(salidaLinea.salidaCantidad()).isEqualByComparingTo("5");
        assertThat(salidaLinea.salidaCostoUnitario()).isEqualByComparingTo("110");
        assertThat(salidaLinea.salidaCostoTotal()).isEqualByComparingTo("550.00");
        assertThat(salidaLinea.saldoCantidad()).isEqualByComparingTo("15");
        assertThat(salidaLinea.saldoCostoUnitario()).isEqualByComparingTo("110");
        assertThat(salidaLinea.saldoCostoTotal()).isEqualByComparingTo("1650.00");
    }

    // Regresión B-1: si llega fechaHasta sin fechaDesde, el inicio se calcula desde fechaHasta.
    @Test
    void b1FechaHastaSinFechaDesdeUsaPrimerDiaDelMesDeFechaHasta() {
        KardexResponse kardex = kardexService.generar(1L, null, LocalDate.of(2026, 11, 30));

        assertThat(kardex.fechaDesde()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(kardex.fechaHasta()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(kardex.lineas()).isEmpty();
        assertThat(kardex.saldoAnterior()).isNull();
    }
}
