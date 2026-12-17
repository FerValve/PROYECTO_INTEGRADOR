package com.aisa.almacenapi.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aisa.almacenapi.dto.response.DashboardResponse;
import com.aisa.almacenapi.dto.response.DashboardResponse.AlertaStock;
import com.aisa.almacenapi.dto.response.ExistenciaResponse;
import com.aisa.almacenapi.dto.response.PageResponse;
import com.aisa.almacenapi.entity.Movimiento;
import com.aisa.almacenapi.entity.Proveedor;
import com.aisa.almacenapi.entity.enums.EstadoMovimiento;
import com.aisa.almacenapi.entity.enums.MotivoMovimiento;
import com.aisa.almacenapi.entity.enums.TipoDocumento;
import com.aisa.almacenapi.entity.enums.TipoMovimiento;
import com.aisa.almacenapi.repository.MovimientoRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class DashboardServiceImplTest {

    @Mock
    private InventarioService inventarioService;

    @Mock
    private MovimientoRepository movimientoRepository;

    private DashboardServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new DashboardServiceImpl(inventarioService, movimientoRepository);
    }

    @Test
    void administradorVeValorDelInventarioIgualAlTotalDeExistencias() {
        existencias(
                existencia(1L, "PLA-001", "10", 5, "450.0000", false, true),
                existencia(2L, "SOL-001", "4", 5, "200.0000", true, true),
                existencia(3L, "VIE-001", "0", 0, "0.0000", true, false));
        when(movimientoRepository.resumirPorTipo(any(), any(), eq(EstadoMovimiento.REGISTRADO)))
                .thenReturn(List.of());

        DashboardResponse r = service.obtener(true);

        assertThat(r.indicadores().valorInventario()).isEqualByComparingTo("650.00");
        assertThat(r.indicadores().productosActivos()).isEqualTo(2);
    }

    @Test
    void movimientosDelMesSeCuentanSoloRegistradosYDelMesEnCurso() {
        existencias();
        LocalDate hoy = LocalDate.now();
        when(movimientoRepository.resumirPorTipo(
                hoy.withDayOfMonth(1), hoy.withDayOfMonth(hoy.lengthOfMonth()), EstadoMovimiento.REGISTRADO))
                .thenReturn(List.<Object[]>of(
                        new Object[] {TipoMovimiento.INGRESO, 2L, new BigDecimal("1800.0000")},
                        new Object[] {TipoMovimiento.SALIDA, 1L, new BigDecimal("90.5050")}));

        DashboardResponse r = service.obtener(true);

        assertThat(r.indicadores().mesDesde()).isEqualTo(hoy.withDayOfMonth(1));
        assertThat(r.indicadores().ingresosMes().cantidad()).isEqualTo(2);
        assertThat(r.indicadores().ingresosMes().monto()).isEqualByComparingTo("1800.00");
        assertThat(r.indicadores().salidasMes().cantidad()).isEqualTo(1);
        assertThat(r.indicadores().salidasMes().monto()).isEqualByComparingTo("90.51");
    }

    @Test
    void sinMovimientosEnElMesLosIndicadoresQuedanEnCero() {
        existencias();
        when(movimientoRepository.resumirPorTipo(any(), any(), any())).thenReturn(List.of());

        DashboardResponse r = service.obtener(true);

        assertThat(r.indicadores().ingresosMes().cantidad()).isZero();
        assertThat(r.indicadores().salidasMes().monto()).isEqualByComparingTo("0");
    }

    @Test
    void alertaIncluyeSoloProductosActivosEnOBajoSuMinimoOrdenadosPorUrgencia() {
        existencias(
                existencia(1L, "PLA-001", "10", 5, "450.0000", false, true),
                existencia(2L, "SOL-001", "5", 5, "200.0000", true, true),
                existencia(3L, "PER-001", "1", 20, "10.0000", true, true),
                existencia(4L, "VIE-001", "0", 3, "0.0000", true, false));

        List<AlertaStock> alertas = service.obtener(false).alertasStock();

        assertThat(alertas).extracting(AlertaStock::codigo).containsExactly("PER-001", "SOL-001");
        assertThat(alertas.get(1).stockActual()).isEqualByComparingTo("5");
        assertThat(alertas.get(1).stockMinimo()).isEqualTo(5);
    }

    @Test
    void almaceneroNoRecibeIndicadoresPeroSiAlertasYUltimosMovimientos() {
        existencias(existencia(2L, "SOL-001", "4", 5, "200.0000", true, true));
        Proveedor proveedor = Proveedor.builder().id(1L).razonSocial("Aceros del Pacífico S.A.C.").build();
        when(movimientoRepository.findTop5ByOrderByIdDesc()).thenReturn(List.of(
                Movimiento.builder().id(7L).tipo(TipoMovimiento.SALIDA).motivo(MotivoMovimiento.MERMA)
                        .fecha(LocalDate.now()).estado(EstadoMovimiento.ANULADO).destino("Almacén").build(),
                Movimiento.builder().id(6L).tipo(TipoMovimiento.INGRESO).motivo(MotivoMovimiento.COMPRA)
                        .fecha(LocalDate.now()).estado(EstadoMovimiento.REGISTRADO).proveedor(proveedor)
                        .tipoDocumento(TipoDocumento.FACTURA).numeroDocumento("F001-00000001").build()));

        DashboardResponse r = service.obtener(false);

        assertThat(r.indicadores()).isNull();
        assertThat(r.alertasStock()).hasSize(1);
        assertThat(r.ultimosMovimientos()).extracting(DashboardResponse.MovimientoReciente::id)
                .containsExactly(7L, 6L);
        assertThat(r.ultimosMovimientos().get(1).proveedorRazonSocial())
                .isEqualTo("Aceros del Pacífico S.A.C.");
        verify(movimientoRepository, never()).resumirPorTipo(any(), any(), any());
    }

    private void existencias(ExistenciaResponse... filas) {
        List<ExistenciaResponse> contenido = List.of(filas);
        when(inventarioService.listarExistencias(isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageResponse<>(contenido, 0, contenido.size(), contenido.size(), 1, true, true));
    }

    private static ExistenciaResponse existencia(Long id, String codigo, String stock, int minimo,
                                                 String valor, boolean bajoMinimo, boolean activo) {
        return new ExistenciaResponse(id, codigo, "Producto " + codigo, 1L, "ACE", "Acero naval", 1L,
                "Unidad", new BigDecimal(stock), minimo, BigDecimal.ONE, new BigDecimal(valor),
                bajoMinimo, activo);
    }
}
