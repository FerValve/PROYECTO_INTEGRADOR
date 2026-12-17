package com.aisa.almacenapi.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aisa.almacenapi.dto.response.ExistenciaResponse;
import com.aisa.almacenapi.dto.response.KardexLineaResponse;
import com.aisa.almacenapi.dto.response.KardexResponse;
import com.aisa.almacenapi.dto.response.PageResponse;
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
import com.aisa.almacenapi.reporte.Reporte.Dato;
import com.aisa.almacenapi.reporte.Reporte.EstiloFila;
import com.aisa.almacenapi.reporte.Reporte.Fila;
import com.aisa.almacenapi.repository.CategoriaRepository;
import com.aisa.almacenapi.repository.MovimientoRepository;
import com.aisa.almacenapi.repository.ProveedorRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Pageable;

/** HU-12 · Contenido de los reportes: filtros, filas, subtotales y totales. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReporteServiceImplTest {

    private static final LocalDate DIA_1 = LocalDate.of(2026, 12, 1);
    private static final LocalDate DIA_2 = LocalDate.of(2026, 12, 31);

    @Mock
    private InventarioService inventarioService;

    @Mock
    private KardexService kardexService;

    @Mock
    private MovimientoRepository movimientoRepository;

    @Mock
    private CategoriaRepository categoriaRepository;

    @Mock
    private ProveedorRepository proveedorRepository;

    private ReporteServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ReporteServiceImpl(inventarioService, kardexService, movimientoRepository,
                categoriaRepository, proveedorRepository,
                "20408771774", "ATLANTIC INTERNATIONAL SUD AMERICA E.I.R.L.");
    }

    // ------------------------------------------------------------------ Existencias

    @Test
    void existenciasIncluyeColumnasTotalGeneralYAlertaDeStockMinimo() {
        existencias(
                existencia(1L, "PLA-001", "10", 5, "110.0000", false),
                existencia(2L, "SOL-001", "5", 5, "120.0000", true));

        Reporte reporte = service.existencias(null);

        assertThat(reporte.titulo()).isEqualTo("Existencias valorizadas");
        assertThat(reporte.nombreArchivo()).startsWith("existencias_");
        assertThat(reporte.columnas()).extracting(Reporte.Columna::titulo).containsExactly(
                "Código", "Descripción", "Categoría", "Unidad", "Estado", "Stock", "Stock mínimo",
                "Costo promedio", "Valor total");
        assertThat(reporte.filas()).hasSize(3);
        assertThat(reporte.filas().get(0).celdas().get(4)).isEqualTo("Activo");
        assertThat(reporte.filas().get(1).celdas().get(4)).isEqualTo("Activo");
        assertThat(reporte.filas().get(1).estilo()).isEqualTo(EstiloFila.ALERTA);
        assertThat(reporte.filas().get(2).estilo()).isEqualTo(EstiloFila.TOTAL);
        assertThat(reporte.filas().get(2).celdas().get(0)).isEqualTo("Total general");
        assertThat((BigDecimal) reporte.filas().get(2).celdas().get(8))
                .isEqualByComparingTo("1700.00");
        assertThat(reporte.cabecera()).contains(
                new Dato("Empresa", "ATLANTIC INTERNATIONAL SUD AMERICA E.I.R.L. · RUC 20408771774"),
                new Dato("Categoría", "Todas"),
                new Dato("Valor total", "S/ 1700.00"));
        assertThat(reporte.notas()).anyMatch(nota -> nota.contains("1 producto"));
        verify(inventarioService).listarExistencias(isNull(), isNull(), any(Pageable.class));
    }

    @Test
    void existenciasFiltraPorCategoriaYLaMuestraEnLaCabecera() {
        when(categoriaRepository.findById(3L)).thenReturn(Optional.of(
                Categoria.builder().id(3L).codigo("ACE").nombre("Acero naval").build()));
        ExistenciaResponse fila = existencia(1L, "PLA-001", "10", 5, "110.0000", false);
        when(inventarioService.listarExistencias(eq(3L), isNull(), any(Pageable.class)))
                .thenReturn(pagina(fila));

        Reporte reporte = service.existencias(3L);

        assertThat(reporte.cabecera()).contains(new Dato("Categoría", "Acero naval"));
        verify(inventarioService).listarExistencias(eq(3L), isNull(), any(Pageable.class));
    }

    @Test
    void existenciasSinFilasDevuelveNoEncontrado() {
        existencias();

        assertThatThrownBy(() -> service.existencias(null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage(ReporteServiceImpl.SIN_DATOS);
    }

    // ------------------------------------------------------------------ Movimientos

    @Test
    void movimientosSinAgrupacionMuestraFilasYTotalizaCadaTipoSinContarAnulados() {
        Movimiento ingreso = movimiento(1L, TipoMovimiento.INGRESO, MotivoMovimiento.COMPRA,
                EstadoMovimiento.REGISTRADO);
        ingreso.setProveedor(proveedor("Aceros del Oriente S.A.C."));
        ingreso.setTipoDocumento(TipoDocumento.FACTURA);
        ingreso.setNumeroDocumento("F001-00001234");

        Movimiento salida = movimiento(2L, TipoMovimiento.SALIDA, MotivoMovimiento.DESPACHO_OBRA,
                EstadoMovimiento.REGISTRADO);
        salida.setDestino("Obra: Chata fluvial 01");

        Movimiento anulado = movimiento(3L, TipoMovimiento.INGRESO, MotivoMovimiento.COMPRA,
                EstadoMovimiento.ANULADO);
        anulado.setProveedor(proveedor("Aceros del Oriente S.A.C."));

        when(movimientoRepository.buscarParaReporte(DIA_1, DIA_2, null, null, null, null))
                .thenReturn(List.of(ingreso, salida, anulado));
        when(movimientoRepository.sumarMontos(anyCollection())).thenReturn(List.<Object[]>of(
                new Object[] {1L, new BigDecimal("1000.0000")},
                new Object[] {2L, new BigDecimal("550.0000")},
                new Object[] {3L, new BigDecimal("300.0000")}));

        Reporte reporte = service.movimientos(DIA_1, DIA_2, null, null, null, null,
                AgrupacionMovimientos.NINGUNA);

        assertThat(reporte.titulo()).isEqualTo("Reporte de movimientos");
        assertThat(reporte.columnas()).hasSize(8);
        assertThat(reporte.filas()).hasSize(5);
        assertThat(reporte.filas().get(2).estilo()).isEqualTo(EstiloFila.ANULADA);
        assertThat(reporte.filas().get(3).celdas().get(5)).isEqualTo("Total ingresos (1)");
        assertThat((BigDecimal) reporte.filas().get(3).celdas().get(7)).isEqualByComparingTo("1000.00");
        assertThat(reporte.filas().get(4).celdas().get(5)).isEqualTo("Total salidas (1)");
        assertThat((BigDecimal) reporte.filas().get(4).celdas().get(7)).isEqualByComparingTo("550.00");
        assertThat(reporte.notas()).anyMatch(nota -> nota.contains("movimientos anulados (1)"));
        assertThat(reporte.cabecera()).contains(new Dato("Movimientos", "3"));
    }

    @Test
    void ingresosPorProveedorAgrupaConSubtotalesYTotalGeneral() {
        Movimiento uno = movimiento(1L, TipoMovimiento.INGRESO, MotivoMovimiento.COMPRA,
                EstadoMovimiento.REGISTRADO);
        uno.setProveedor(proveedor("Aceros del Oriente S.A.C."));
        Movimiento dos = movimiento(2L, TipoMovimiento.INGRESO, MotivoMovimiento.COMPRA,
                EstadoMovimiento.REGISTRADO);
        dos.setProveedor(proveedor("Aceros del Oriente S.A.C."));
        Movimiento tres = movimiento(3L, TipoMovimiento.INGRESO, MotivoMovimiento.DEVOLUCION,
                EstadoMovimiento.REGISTRADO);
        tres.setProveedor(proveedor("Zeta Proveedores S.A.C."));

        when(movimientoRepository.buscarParaReporte(DIA_1, DIA_2, TipoMovimiento.INGRESO,
                null, null, null)).thenReturn(List.of(uno, dos, tres));
        when(movimientoRepository.sumarMontos(anyCollection())).thenReturn(List.<Object[]>of(
                new Object[] {1L, new BigDecimal("100.0000")},
                new Object[] {2L, new BigDecimal("200.0000")},
                new Object[] {3L, new BigDecimal("300.0000")}));

        Reporte reporte = service.movimientos(DIA_1, DIA_2, null, null, null, null,
                AgrupacionMovimientos.PROVEEDOR);

        assertThat(reporte.titulo()).isEqualTo("Ingresos por proveedor");
        assertThat(reporte.nombreArchivo()).startsWith("ingresos-por-proveedor_");
        assertThat(reporte.filas()).hasSize(6);
        assertThat(reporte.filas().get(2).celdas().get(5)).isEqualTo("Subtotal Aceros del Oriente S.A.C. (2)");
        assertThat((BigDecimal) reporte.filas().get(2).celdas().get(7)).isEqualByComparingTo("300.00");
        assertThat(reporte.filas().get(5).celdas().get(5)).isEqualTo("Total general (3)");
        assertThat((BigDecimal) reporte.filas().get(5).celdas().get(7)).isEqualByComparingTo("600.00");
        verify(movimientoRepository).buscarParaReporte(DIA_1, DIA_2, TipoMovimiento.INGRESO,
                null, null, null);
    }

    @Test
    void salidasPorMotivoAgrupaConSubtotalesYTotalGeneral() {
        Movimiento uno = movimiento(1L, TipoMovimiento.SALIDA, MotivoMovimiento.DESPACHO_OBRA,
                EstadoMovimiento.REGISTRADO);
        Movimiento dos = movimiento(2L, TipoMovimiento.SALIDA, MotivoMovimiento.DESPACHO_OBRA,
                EstadoMovimiento.REGISTRADO);
        Movimiento tres = movimiento(3L, TipoMovimiento.SALIDA, MotivoMovimiento.MERMA,
                EstadoMovimiento.REGISTRADO);

        when(movimientoRepository.buscarParaReporte(DIA_1, DIA_2, TipoMovimiento.SALIDA,
                null, null, null)).thenReturn(List.of(uno, dos, tres));
        when(movimientoRepository.sumarMontos(anyCollection())).thenReturn(List.<Object[]>of(
                new Object[] {1L, new BigDecimal("50.0000")},
                new Object[] {2L, new BigDecimal("50.0000")},
                new Object[] {3L, new BigDecimal("20.0000")}));

        Reporte reporte = service.movimientos(DIA_1, DIA_2, null, null, null, null,
                AgrupacionMovimientos.MOTIVO);

        assertThat(reporte.titulo()).isEqualTo("Salidas por motivo");
        assertThat(reporte.filas()).hasSize(6);
        assertThat(reporte.filas().get(2).celdas().get(5)).isEqualTo("Subtotal Despacho a obra (2)");
        assertThat((BigDecimal) reporte.filas().get(2).celdas().get(7)).isEqualByComparingTo("100.00");
        assertThat(reporte.filas().get(5).celdas().get(5)).isEqualTo("Total general (3)");
        assertThat((BigDecimal) reporte.filas().get(5).celdas().get(7)).isEqualByComparingTo("120.00");
        verify(movimientoRepository).buscarParaReporte(DIA_1, DIA_2, TipoMovimiento.SALIDA,
                null, null, null);
    }

    @Test
    void movimientosRechazaUnTipoIncompatibleConLaAgrupacion() {
        assertThatThrownBy(() -> service.movimientos(DIA_1, DIA_2, TipoMovimiento.SALIDA,
                null, null, null, AgrupacionMovimientos.PROVEEDOR))
                .isInstanceOf(ValidationException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors())
                        .containsKey("tipo"));
    }

    @Test
    void movimientosRechazaUnRangoInvertido() {
        assertThatThrownBy(() -> service.movimientos(DIA_2, DIA_1, null,
                null, null, null, AgrupacionMovimientos.NINGUNA))
                .isInstanceOf(ValidationException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors())
                        .containsKey("fechaDesde"));
    }

    @Test
    void movimientosSinFilasDevuelveNoEncontrado() {
        when(movimientoRepository.buscarParaReporte(DIA_1, DIA_2, null, null, null, null))
                .thenReturn(List.of());

        assertThatThrownBy(() -> service.movimientos(DIA_1, DIA_2, null,
                null, null, null, AgrupacionMovimientos.NINGUNA))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage(ReporteServiceImpl.SIN_DATOS);
    }

    // ------------------------------------------------------------------ Kardex

    @Test
    void kardexIncluyeSaldoAnteriorReversionYFilaDeTotales() {
        KardexLineaResponse saldoAnterior = lineaKardex(DIA_1, false, null,
                null, null, null, null, null, null,
                "10.000", "100.0000", "1000.00");
        KardexLineaResponse ingreso = lineaKardex(DIA_1, false, EstadoMovimiento.REGISTRADO,
                "10.000", "120.0000", "1200.00", null, null, null,
                "20.000", "110.0000", "2200.00");
        KardexLineaResponse salida = lineaKardex(DIA_1, false, EstadoMovimiento.ANULADO,
                null, null, null, "5.000", "110.0000", "550.00",
                "15.000", "110.0000", "1650.00");
        KardexLineaResponse reversion = lineaKardex(DIA_2, true, EstadoMovimiento.ANULADO,
                "5.000", "110.0000", "550.00", null, null, null,
                "20.000", "110.0000", "2200.00");

        when(kardexService.generar(1L, DIA_1, DIA_2)).thenReturn(new KardexResponse(
                DIA_1, DIA_2, "20408771774", "ATLANTIC INTERNATIONAL SUD AMERICA E.I.R.L.",
                "Almacén Puerto Masusa", 1L, "PLA-001", "05 - Suministros diversos",
                "Plancha de acero naval", "Plancha (PL)", "Promedio ponderado",
                saldoAnterior, List.of(ingreso, salida, reversion),
                new BigDecimal("15.000"), new BigDecimal("1750.00"),
                new BigDecimal("5.000"), new BigDecimal("550.00"),
                new BigDecimal("20.000"), new BigDecimal("110.0000"), new BigDecimal("2200.00")));

        Reporte reporte = service.kardex(1L, DIA_1, DIA_2);

        assertThat(reporte.titulo()).isEqualTo("Kardex valorizado - PLA-001");
        assertThat(reporte.grupos()).hasSize(5);
        assertThat(reporte.columnas()).hasSize(15);
        assertThat(reporte.horizontal()).isTrue();
        assertThat(reporte.filas()).hasSize(5);
        assertThat(reporte.filas().get(0).estilo()).isEqualTo(EstiloFila.DESTACADA);
        assertThat(reporte.filas().get(2).estilo()).isEqualTo(EstiloFila.ANULADA);
        assertThat(reporte.filas().get(3).estilo()).isEqualTo(EstiloFila.REVERSION);
        assertThat(reporte.filas().get(4).estilo()).isEqualTo(EstiloFila.TOTAL);
        assertThat(reporte.filas().get(4).celdas().get(5)).isEqualTo("Totales del periodo");
        assertThat(celda(reporte, 4, 6)).isEqualByComparingTo("15");
        assertThat(celda(reporte, 4, 8)).isEqualByComparingTo("1750.00");
        assertThat(celda(reporte, 4, 9)).isEqualByComparingTo("5");
        assertThat(celda(reporte, 4, 11)).isEqualByComparingTo("550.00");
        assertThat(celda(reporte, 4, 12)).isEqualByComparingTo("20");
        assertThat(celda(reporte, 4, 13)).isEqualByComparingTo("110");
        assertThat(celda(reporte, 4, 14)).isEqualByComparingTo("2200.00");
        assertThat(reporte.notas()).anyMatch(nota -> nota.contains("reversiones"));
    }

    @Test
    void kardexSinMovimientosNiSaldoAnteriorDevuelveNoEncontrado() {
        when(kardexService.generar(1L, DIA_1, DIA_2)).thenReturn(new KardexResponse(
                DIA_1, DIA_2, "20408771774", "ATLANTIC INTERNATIONAL SUD AMERICA E.I.R.L.",
                "Almacén Puerto Masusa", 1L, "PLA-001", "05 - Suministros diversos",
                "Plancha de acero naval", "Plancha (PL)", "Promedio ponderado",
                null, List.of(),
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));

        assertThatThrownBy(() -> service.kardex(1L, DIA_1, DIA_2))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage(ReporteServiceImpl.SIN_DATOS);
    }

    // HU-12 C1: el total general del reporte coincide con la suma de las existencias (misma fuente que /api/existencias).
    @Test
    void c1TotalReporteExistenciasCoincideConTotalDeExistencias() {
        ExistenciaResponse e1 = existencia(1L, "PLA-001", "10", 5, "100.0000", false);
        ExistenciaResponse e2 = existencia(2L, "SOL-001", "4", 0, "25.5000", false);
        existencias(e1, e2);

        Reporte reporte = service.existencias(null);
        BigDecimal totalExistencias = e1.valorTotal().add(e2.valorTotal());

        assertThat(celda(reporte, 2, 8)).isEqualByComparingTo(totalExistencias);
        assertThat(reporte.cabecera()).contains(new Dato("Valor total", "S/ " + totalExistencias.setScale(2).toPlainString()));
    }

    // HU-12 C5: rango/agrupación sin movimientos no genera archivo vacío (devuelve "no hay datos").
    @Test
    void movimientosAgrupadosPorProveedorSinDatosDevuelveNoEncontrado() {
        when(movimientoRepository.buscarParaReporte(any(), any(), any(), any(), isNull(), isNull()))
                .thenReturn(List.of());

        assertThatThrownBy(() -> service.movimientos(DIA_1, DIA_2, null, null, null, null,
                AgrupacionMovimientos.PROVEEDOR))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage(ReporteServiceImpl.SIN_DATOS);
    }

    @Test
    void movimientosAgrupadosPorMotivoSinDatosDevuelveNoEncontrado() {
        when(movimientoRepository.buscarParaReporte(any(), any(), any(), any(), isNull(), isNull()))
                .thenReturn(List.of());

        assertThatThrownBy(() -> service.movimientos(DIA_1, DIA_2, null, null, null, null,
                AgrupacionMovimientos.MOTIVO))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage(ReporteServiceImpl.SIN_DATOS);
    }
    // ------------------------------------------------------------------ Datos de prueba

    private void existencias(ExistenciaResponse... filas) {
        when(inventarioService.listarExistencias(isNull(), isNull(), any(Pageable.class)))
                .thenReturn(pagina(filas));
    }

    private static PageResponse<ExistenciaResponse> pagina(ExistenciaResponse... filas) {
        List<ExistenciaResponse> contenido = List.of(filas);
        return new PageResponse<>(contenido, 0, contenido.size(),
                contenido.size(), 1, true, true);
    }

    private static ExistenciaResponse existencia(Long id, String codigo, String stock, int minimo,
                                                 String costo, boolean bajoMinimo) {
        BigDecimal stockActual = new BigDecimal(stock);
        BigDecimal costoPromedio = new BigDecimal(costo);
        return new ExistenciaResponse(id, codigo, "Producto " + codigo, 1L, "ACE", "Acero naval",
                1L, "Unidad", stockActual, minimo, costoPromedio,
                stockActual.multiply(costoPromedio), bajoMinimo, true);
    }

    private static Movimiento movimiento(Long id, TipoMovimiento tipo, MotivoMovimiento motivo,
                                         EstadoMovimiento estado) {
        return Movimiento.builder()
                .id(id)
                .tipo(tipo)
                .motivo(motivo)
                .fecha(DIA_1)
                .estado(estado)
                .build();
    }

    private static Proveedor proveedor(String razonSocial) {
        return Proveedor.builder().id(1L).ruc("20123456789").razonSocial(razonSocial).build();
    }

    private static KardexLineaResponse lineaKardex(LocalDate fecha, boolean reversion,
                                                   EstadoMovimiento estado,
                                                   String entradaCantidad, String entradaCosto,
                                                   String entradaTotal, String salidaCantidad,
                                                   String salidaCosto, String salidaTotal,
                                                   String saldoCantidad, String saldoCosto,
                                                   String saldoTotal) {
        return new KardexLineaResponse(
                1L, fecha, "00", "Otros", "SI", "00000001", "16", "Saldo inicial",
                "Detalle de prueba", estado, reversion,
                decimal(entradaCantidad), decimal(entradaCosto), decimal(entradaTotal),
                decimal(salidaCantidad), decimal(salidaCosto), decimal(salidaTotal),
                decimal(saldoCantidad), decimal(saldoCosto), decimal(saldoTotal));
    }

    private static BigDecimal decimal(String valor) {
        return valor != null ? new BigDecimal(valor) : null;
    }

    private static BigDecimal celda(Reporte reporte, int fila, int columna) {
        return (BigDecimal) reporte.filas().get(fila).celdas().get(columna);
    }
}
