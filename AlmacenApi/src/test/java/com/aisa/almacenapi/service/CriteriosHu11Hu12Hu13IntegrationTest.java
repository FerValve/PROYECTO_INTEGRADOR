package com.aisa.almacenapi.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.aisa.almacenapi.dto.request.IngresoDetalleRequest;
import com.aisa.almacenapi.dto.request.IngresoRequest;
import com.aisa.almacenapi.dto.request.SalidaDetalleRequest;
import com.aisa.almacenapi.dto.request.SalidaRequest;
import com.aisa.almacenapi.dto.response.DashboardResponse;
import com.aisa.almacenapi.dto.response.ExistenciaResponse;
import com.aisa.almacenapi.dto.response.PageResponse;
import com.aisa.almacenapi.entity.Categoria;
import com.aisa.almacenapi.entity.Producto;
import com.aisa.almacenapi.entity.Proveedor;
import com.aisa.almacenapi.entity.UnidadMedida;
import com.aisa.almacenapi.entity.enums.MotivoMovimiento;
import com.aisa.almacenapi.entity.enums.TipoDocumento;
import com.aisa.almacenapi.reporte.Reporte;
import com.aisa.almacenapi.repository.CategoriaRepository;
import com.aisa.almacenapi.repository.ProductoRepository;
import com.aisa.almacenapi.repository.ProveedorRepository;
import com.aisa.almacenapi.repository.UnidadMedidaRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CriteriosHu11Hu12Hu13IntegrationTest {

    @Autowired private InventarioService inventarioService;
    @Autowired private ReporteService reporteService;
    @Autowired private DashboardService dashboardService;
    @Autowired private ProductoRepository productoRepository;
    @Autowired private ProveedorRepository proveedorRepository;
    @Autowired private CategoriaRepository categoriaRepository;
    @Autowired private UnidadMedidaRepository unidadMedidaRepository;

    private Proveedor proveedor;
    private Categoria categoria;
    private UnidadMedida unidad;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "admin", null, List.of(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"))));

        categoria = categoriaRepository.save(Categoria.builder()
                .codigo("CAT-CRT")
                .nombre("Categoria criterios")
                .activo(true)
                .build());
        unidad = unidadMedidaRepository.save(UnidadMedida.builder()
                .nombre("UND criterios")
                .activo(true)
                .build());
        proveedor = proveedorRepository.save(Proveedor.builder()
                .ruc("20999000001")
                .razonSocial("Proveedor Criterios SAC")
                .build());
    }

    // HU-12 C1 / HU-13 C1: total del reporte de existencias = total de /api/existencias y = dashboard.
    @Test
    void hu12C1_hu13C1_totalReporteExistenciasCoincideConExistenciasYDashboard() {
        Producto p1 = crearProducto("CRT-001", "Producto A", 0);
        Producto p2 = crearProducto("CRT-002", "Producto B", 0);

        ingresar(p1.getId(), 10, "100.00", LocalDate.now().minusDays(2), "F001-CR001");
        ingresar(p2.getId(), 4, "25.00", LocalDate.now().minusDays(2), "F001-CR002");

        PageResponse<ExistenciaResponse> existencias = inventarioService.listarExistencias(null, null, Pageable.unpaged());
        BigDecimal totalExistencias = existencias.content().stream()
                .map(ExistenciaResponse::valorTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Reporte reporte = reporteService.existencias(null);
        BigDecimal totalReporte = (BigDecimal) reporte.filas().get(reporte.filas().size() - 1).celdas().get(8);

        DashboardResponse dashboard = dashboardService.obtener(true);

        assertThat(totalReporte).isEqualByComparingTo(totalExistencias);
        assertThat(dashboard.indicadores().valorInventario()).isEqualByComparingTo(totalExistencias);
        assertThat(dashboard.indicadores().productosActivos()).isEqualTo(
                existencias.content().stream().filter(ExistenciaResponse::activo).count());
    }

    // HU-13 C3: stock 10, mínimo 5; tras salida de 5 aparece en alerta con stock actual y mínimo.
    // HU-13 C4: ingreso que supera el mínimo hace que deje de aparecer.
    @Test
    void hu13C3C4_salidaActivaAlertaEIngresoLaQuita() {
        Producto producto = crearProducto("CRT-003", "Producto alerta", 5);

        ingresar(producto.getId(), 10, "50.00", LocalDate.now().minusDays(3), "F001-CR003");

        inventarioService.registrarSalida(new SalidaRequest(
                LocalDate.now().minusDays(2),
                MotivoMovimiento.CONSUMO_INTERNO,
                "Obra",
                "Activa alerta",
                List.of(new SalidaDetalleRequest(producto.getId(), new BigDecimal("5")))));

        DashboardResponse conAlerta = dashboardService.obtener(true);
        assertThat(conAlerta.alertasStock())
                .anyMatch(a -> a.productoId().equals(producto.getId())
                        && a.stockActual().compareTo(new BigDecimal("5")) == 0
                        && a.stockMinimo() == 5);

        ingresar(producto.getId(), 1, "50.00", LocalDate.now().minusDays(1), "F001-CR004");

        DashboardResponse sinAlerta = dashboardService.obtener(true);
        assertThat(sinAlerta.alertasStock())
                .noneMatch(a -> a.productoId().equals(producto.getId()));
    }

    // B-5 regresión: activo con stockMinimo 0 y stock 0 NO debe aparecer en alerta.
    @Test
    void b5_productoActivoConMinimoCeroNoGeneraAlerta() {
        Producto producto = crearProducto("CRT-004", "Producto sin minimo", 0);
        // Sin movimientos: stock 0, mínimo 0.

        DashboardResponse dashboard = dashboardService.obtener(true);
        assertThat(dashboard.alertasStock())
                .noneMatch(a -> a.productoId().equals(producto.getId()));

        PageResponse<ExistenciaResponse> existencias = inventarioService.listarExistencias(null, null, Pageable.unpaged());
        ExistenciaResponse existencia = existencias.content().stream()
                .filter(e -> e.id().equals(producto.getId()))
                .findFirst().orElseThrow();
        assertThat(existencia.bajoMinimo()).isFalse();
    }

    private Producto crearProducto(String codigo, String descripcion, int stockMinimo) {
        return productoRepository.save(Producto.builder()
                .codigo(codigo)
                .descripcion(descripcion)
                .categoria(categoria)
                .unidadMedida(unidad)
                .stockMinimo(stockMinimo)
                .activo(true)
                .build());
    }

    private void ingresar(Long productoId, int cantidad, String costo, LocalDate fecha, String numeroDocumento) {
        inventarioService.registrarIngreso(new IngresoRequest(
                fecha,
                proveedor.getId(),
                TipoDocumento.FACTURA,
                numeroDocumento,
                MotivoMovimiento.COMPRA,
                "Ingreso prueba",
                List.of(new IngresoDetalleRequest(productoId, new BigDecimal(cantidad), new BigDecimal(costo)))));
    }
}
