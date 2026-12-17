package com.aisa.almacenapi.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.aisa.almacenapi.dto.request.AnulacionRequest;
import com.aisa.almacenapi.dto.request.IngresoDetalleRequest;
import com.aisa.almacenapi.dto.request.IngresoRequest;
import com.aisa.almacenapi.dto.request.SalidaDetalleRequest;
import com.aisa.almacenapi.dto.request.SalidaRequest;
import com.aisa.almacenapi.dto.response.KardexLineaResponse;
import com.aisa.almacenapi.dto.response.KardexResponse;
import com.aisa.almacenapi.dto.response.MovimientoResponse;
import com.aisa.almacenapi.entity.Categoria;
import com.aisa.almacenapi.entity.Producto;
import com.aisa.almacenapi.entity.Proveedor;
import com.aisa.almacenapi.entity.UnidadMedida;
import com.aisa.almacenapi.entity.enums.EstadoMovimiento;
import com.aisa.almacenapi.entity.enums.MotivoMovimiento;
import com.aisa.almacenapi.entity.enums.TipoDocumento;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Caso numérico de HU-11: dos ingresos al mismo producto, una salida valorizada y su anulación.
 *
 * <p>10 u a S/ 100 + 10 u a S/ 120 = 20 u a S/ 110. La salida de 5 deja 15 u por S/ 1 650.
 * Al anular la salida, la reversión devuelve 5 u a S/ 110 y el saldo final queda en 20 u por
 * S/ 2 200, igual que el stock del producto.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class KardexAnulacionSalidaIntegrationTest {

    private static final LocalDate DIA_INGRESO_1 = LocalDate.now().minusDays(3);
    private static final LocalDate DIA_INGRESO_2 = LocalDate.now().minusDays(2);
    private static final LocalDate DIA_SALIDA = LocalDate.now().minusDays(1);

    @Autowired
    private InventarioService inventarioService;

    @Autowired
    private KardexService kardexService;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private ProveedorRepository proveedorRepository;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Autowired
    private UnidadMedidaRepository unidadMedidaRepository;

    private Producto producto;
    private Proveedor proveedor;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "admin", null, List.of(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"))));

        Categoria categoria = categoriaRepository.findByNombreIgnoreCase("Pruebas de kardex")
                .orElseGet(() -> categoriaRepository.save(Categoria.builder()
                        .codigo("CAT-KARDEX")
                        .nombre("Pruebas de kardex")
                        .build()));
        UnidadMedida unidad = unidadMedidaRepository.findByNombreIgnoreCase("Unidad")
                .orElseGet(() -> unidadMedidaRepository.save(UnidadMedida.builder()
                        .nombre("Unidad")
                        .abreviatura("UND")
                        .build()));
        producto = productoRepository.save(Producto.builder()
                .codigo("KARDEX-ANULACION")
                .descripcion("Producto de prueba de anulación")
                .categoria(categoria)
                .unidadMedida(unidad)
                .stockMinimo(5)
                .stockActual(BigDecimal.ZERO)
                .costoPromedio(BigDecimal.ZERO)
                .activo(true)
                .build());
        proveedor = proveedorRepository.findByRuc("20123456789")
                .orElseGet(() -> proveedorRepository.save(Proveedor.builder()
                        .ruc("20123456789")
                        .razonSocial("Proveedor de prueba S.A.C.")
                        .build()));
    }

    @Test
    void laSalidaAnuladaSeRevierteYElSaldoFinalCuadraConElStock() {
        inventarioService.registrarIngreso(ingreso(DIA_INGRESO_1, "10.000", "100.0000"));
        inventarioService.registrarIngreso(ingreso(DIA_INGRESO_2, "10.000", "120.0000"));

        assertThat(producto.getStockActual()).isEqualByComparingTo("20.000");
        assertThat(producto.getCostoPromedio()).isEqualByComparingTo("110.0000");

        MovimientoResponse salida = inventarioService.registrarSalida(salida(DIA_SALIDA, "5.000"));
        assertThat(producto.getStockActual()).isEqualByComparingTo("15.000");
        assertThat(producto.getCostoPromedio()).isEqualByComparingTo("110.0000");

        inventarioService.anular(salida.id(), new AnulacionRequest("Error de digitación"));
        assertThat(producto.getStockActual()).isEqualByComparingTo("20.000");
        assertThat(producto.getCostoPromedio()).isEqualByComparingTo("110.0000");

        KardexResponse kardex = kardexService.generar(producto.getId(), DIA_INGRESO_1, LocalDate.now());

        assertThat(kardex.lineas()).hasSize(4);
        assertThat(kardex.saldoAnterior()).isNull();

        KardexLineaResponse salidaOriginal = kardex.lineas().get(2);
        assertThat(salidaOriginal.estado()).isEqualTo(EstadoMovimiento.ANULADO);
        assertThat(salidaOriginal.reversion()).isFalse();
        assertThat(salidaOriginal.salidaCantidad()).isEqualByComparingTo("5");
        assertThat(salidaOriginal.salidaCostoUnitario()).isEqualByComparingTo("110");
        assertThat(salidaOriginal.salidaCostoTotal()).isEqualByComparingTo("550.00");
        assertThat(salidaOriginal.saldoCantidad()).isEqualByComparingTo("15");
        assertThat(salidaOriginal.saldoCostoTotal()).isEqualByComparingTo("1650.00");

        KardexLineaResponse reversion = kardex.lineas().get(3);
        assertThat(reversion.reversion()).isTrue();
        assertThat(reversion.entradaCantidad()).isEqualByComparingTo("5");
        assertThat(reversion.entradaCostoUnitario()).isEqualByComparingTo("110");
        assertThat(reversion.entradaCostoTotal()).isEqualByComparingTo("550.00");
        assertThat(reversion.saldoCantidad()).isEqualByComparingTo("20");
        assertThat(reversion.saldoCostoUnitario()).isEqualByComparingTo("110");
        assertThat(reversion.saldoCostoTotal()).isEqualByComparingTo("2200.00");

        assertThat(kardex.saldoFinalCantidad()).isEqualByComparingTo(producto.getStockActual());
        assertThat(kardex.saldoFinalCostoUnitario()).isEqualByComparingTo(producto.getCostoPromedio());
        assertThat(kardex.saldoFinalCostoTotal()).isEqualByComparingTo("2200.00");
    }

    private IngresoRequest ingreso(LocalDate fecha, String cantidad, String costoUnitario) {
        return new IngresoRequest(fecha, proveedor.getId(), TipoDocumento.FACTURA,
                "F001-00000001", MotivoMovimiento.COMPRA, null,
                List.of(new IngresoDetalleRequest(producto.getId(),
                        new BigDecimal(cantidad), new BigDecimal(costoUnitario))));
    }

    private SalidaRequest salida(LocalDate fecha, String cantidad) {
        return new SalidaRequest(fecha, MotivoMovimiento.DESPACHO_OBRA, "Obra de prueba", null,
                List.of(new SalidaDetalleRequest(producto.getId(), new BigDecimal(cantidad))));
    }
}
