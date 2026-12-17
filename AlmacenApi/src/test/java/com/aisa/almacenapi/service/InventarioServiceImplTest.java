package com.aisa.almacenapi.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aisa.almacenapi.dto.request.AnulacionRequest;
import com.aisa.almacenapi.dto.request.IngresoDetalleRequest;
import com.aisa.almacenapi.dto.request.IngresoRequest;
import com.aisa.almacenapi.dto.request.SalidaDetalleRequest;
import com.aisa.almacenapi.dto.request.SalidaRequest;
import com.aisa.almacenapi.dto.request.SaldoInicialDetalleRequest;
import com.aisa.almacenapi.dto.request.SaldoInicialRequest;
import com.aisa.almacenapi.dto.response.ExistenciaResponse;
import com.aisa.almacenapi.dto.response.MovimientoResponse;
import com.aisa.almacenapi.dto.response.PageResponse;
import com.aisa.almacenapi.entity.Categoria;
import com.aisa.almacenapi.entity.Movimiento;
import com.aisa.almacenapi.entity.MovimientoDetalle;
import com.aisa.almacenapi.entity.Producto;
import com.aisa.almacenapi.entity.Proveedor;
import com.aisa.almacenapi.entity.UnidadMedida;
import com.aisa.almacenapi.entity.Usuario;
import com.aisa.almacenapi.entity.enums.EstadoMovimiento;
import com.aisa.almacenapi.entity.enums.MotivoMovimiento;
import com.aisa.almacenapi.entity.enums.TipoDocumento;
import com.aisa.almacenapi.entity.enums.TipoMovimiento;
import com.aisa.almacenapi.exception.ConflictException;
import com.aisa.almacenapi.exception.ValidationException;
import com.aisa.almacenapi.repository.MovimientoRepository;
import com.aisa.almacenapi.repository.ProductoRepository;
import com.aisa.almacenapi.repository.ProveedorRepository;
import com.aisa.almacenapi.repository.UsuarioRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class InventarioServiceImplTest {

    private static final String GRUPO = "GRUPO CHARLIE - T2";

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private ProveedorRepository proveedorRepository;

    @Mock
    private MovimientoRepository movimientoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private InventarioServiceImpl inventarioService;

    private Usuario usuario;
    private final LocalDate fecha = LocalDate.of(2026, 11, 30);

    @BeforeEach
    void setUp() {
        usuario = Usuario.builder()
                .id(1L)
                .nombreCompleto("Administrador")
                .username("admin")
                .password("test")
                .activo(true)
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "admin", null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"))));

        when(usuarioRepository.findByUsername("admin")).thenReturn(Optional.of(usuario));
        when(movimientoRepository.save(any(Movimiento.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void ingresoCalculaCostoPromedioPonderado() {
        Producto producto = producto(1L, "CEM-001", "Cemento", "10.000", "100.0000");
        when(productoRepository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(producto));
        when(proveedorRepository.findById(1L)).thenReturn(Optional.of(proveedor(1L)));

        MovimientoResponse response = inventarioService.registrarIngreso(
                ingresoRequest(new BigDecimal("10.000"), new BigDecimal("120.0000")));

        assertThat(producto.getStockActual()).isEqualByComparingTo("20.000");
        assertThat(producto.getCostoPromedio()).isEqualByComparingTo("110.0000");
        assertThat(response.total()).isEqualByComparingTo("1200.0000");
        assertThat(response.detalles()).hasSize(1);
        assertThat(response.detalles().get(0).saldoCantidad()).isEqualByComparingTo("20.000");
        assertThat(response.detalles().get(0).saldoCostoPromedio()).isEqualByComparingTo("110.0000");
    }

    @Test
    void salidaConStockSuficienteValorizaAlCostoPromedio() {
        Producto producto = producto(1L, "CEM-001", "Cemento", "10.000", "110.0000");
        when(productoRepository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(producto));

        MovimientoResponse response = inventarioService.registrarSalida(
                salidaRequest(new BigDecimal("5.000")));

        assertThat(producto.getStockActual()).isEqualByComparingTo("5.000");
        assertThat(producto.getCostoPromedio()).isEqualByComparingTo("110.0000");
        assertThat(response.detalles().get(0).costoUnitario()).isEqualByComparingTo("110.0000");
        assertThat(response.detalles().get(0).subtotal()).isEqualByComparingTo("550.0000");
        assertThat(response.detalles().get(0).saldoCantidad()).isEqualByComparingTo("5.000");
    }

    @Test
    void salidaConStockInsuficienteRechazaTodaLaOperacion() {
        Producto producto = producto(1L, "CEM-001", "Cemento", "4.000", "110.0000");
        when(productoRepository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(producto));

        assertThatThrownBy(() -> inventarioService.registrarSalida(
                salidaRequest(new BigDecimal("5.000"))))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Stock insuficiente")
                .hasMessageContaining("CEM-001");

        verify(movimientoRepository, never()).save(any(Movimiento.class));
        assertThat(producto.getStockActual()).isEqualByComparingTo("4.000");
    }

    @Test
    void anularIngresoConStockSuficienteRecalculaCostoPromedio() {
        Producto producto = producto(1L, "CEM-001", "Cemento", "20.000", "110.0000");
        Movimiento movimiento = movimiento(10L, TipoMovimiento.INGRESO,
                producto, "10.000", "100.0000");
        when(movimientoRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(movimiento));
        when(productoRepository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(producto));

        MovimientoResponse response = inventarioService.anular(10L,
                new AnulacionRequest("Documento duplicado"));

        assertThat(producto.getStockActual()).isEqualByComparingTo("10.000");
        assertThat(producto.getCostoPromedio()).isEqualByComparingTo("120.0000");
        assertThat(movimiento.getEstado()).isEqualTo(EstadoMovimiento.ANULADO);
        assertThat(response.estado()).isEqualTo(EstadoMovimiento.ANULADO);
        assertThat(movimiento.getDetalles().get(0).getSaldoAnuladoCantidad())
                .isEqualByComparingTo("10.000");
        assertThat(movimiento.getDetalles().get(0).getSaldoAnuladoCostoPromedio())
                .isEqualByComparingTo("120.0000");
    }

    @Test
    void anularIngresoSinStockSuficienteRechazaLaAnulacion() {
        Producto producto = producto(1L, "CEM-001", "Cemento", "5.000", "110.0000");
        Movimiento movimiento = movimiento(10L, TipoMovimiento.INGRESO,
                producto, "10.000", "100.0000");
        when(movimientoRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(movimiento));
        when(productoRepository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(producto));

        assertThatThrownBy(() -> inventarioService.anular(10L,
                new AnulacionRequest("Documento duplicado")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("No se puede anular: el stock quedaría negativo");

        verify(movimientoRepository, never()).save(any(Movimiento.class));
        assertThat(producto.getStockActual()).isEqualByComparingTo("5.000");
    }

    @Test
    void anularSalidaReintegraStockYConservaCostoPromedio() {
        Producto producto = producto(1L, "CEM-001", "Cemento", "10.000", "110.0000");
        Movimiento movimiento = movimiento(11L, TipoMovimiento.SALIDA,
                producto, "5.000", "110.0000");
        when(movimientoRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(movimiento));
        when(productoRepository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(producto));

        inventarioService.anular(11L, new AnulacionRequest("Error de despacho"));

        assertThat(producto.getStockActual()).isEqualByComparingTo("15.000");
        assertThat(producto.getCostoPromedio()).isEqualByComparingTo("110.0000");
        assertThat(movimiento.getDetalles().get(0).getSaldoAnuladoCantidad())
                .isEqualByComparingTo("15.000");
        assertThat(movimiento.getDetalles().get(0).getSaldoAnuladoCostoPromedio())
                .isEqualByComparingTo("110.0000");
    }

    @Test
    void saldoInicialDuplicadoEsRechazado() {
        Producto producto = producto(1L, "CEM-001", "Cemento", "0.000", "0.0000");
        when(productoRepository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(producto));
        when(movimientoRepository.existsByDetallesProductoId(1L)).thenReturn(true);

        assertThatThrownBy(() -> inventarioService.registrarSaldoInicial(
                saldoInicialRequest(new BigDecimal("10.000"), new BigDecimal("100.0000"))))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("ya tiene movimientos");

        verify(movimientoRepository, never()).save(any(Movimiento.class));
    }

    @Test
    void saldoInicialAsignaStockYCostoPromedio() {
        Producto producto = producto(1L, "CEM-001", "Cemento", "0.000", "0.0000");
        when(productoRepository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(producto));
        when(movimientoRepository.existsByDetallesProductoId(1L)).thenReturn(false);

        MovimientoResponse response = inventarioService.registrarSaldoInicial(
                saldoInicialRequest(new BigDecimal("10.000"), new BigDecimal("100.0000")));

        assertThat(producto.getStockActual()).isEqualByComparingTo("10.000");
        assertThat(producto.getCostoPromedio()).isEqualByComparingTo("100.0000");
        assertThat(response.tipo()).isEqualTo(TipoMovimiento.SALDO_INICIAL);
        assertThat(response.total()).isEqualByComparingTo("1000.0000");
    }

    @Test
    void ingresoSinNumeroDocumentoEsRechazadoConCampo() {
        IngresoRequest request = ingresoRequest(new BigDecimal("1.000"), new BigDecimal("100.0000"));
        request.setNumeroDocumento("   ");

        assertThatThrownBy(() -> inventarioService.registrarIngreso(request))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getFieldErrors())
                                .containsEntry("numeroDocumento", "El número de documento es obligatorio"));
    }

    @Test
    void ingresoConCantidadCeroEsRechazadoConCampo() {
        IngresoRequest request = ingresoRequest(new BigDecimal("0.000"), new BigDecimal("100.0000"));

        assertThatThrownBy(() -> inventarioService.registrarIngreso(request))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getFieldErrors())
                                .containsEntry("detalles[0].cantidad", "La cantidad debe ser mayor a 0"));
    }

    @Test
    void existenciasCalculaValorTotalBajoMinimoYActivo() {
        Categoria categoria = Categoria.builder().id(2L).nombre("Materiales").activo(true).build();
        UnidadMedida unidad = UnidadMedida.builder()
                .id(3L).nombre("kilo").abreviatura("KG").activo(true).build();
        Producto producto = Producto.builder()
                .id(1L)
                .codigo("CEM-001")
                .descripcion("Cemento")
                .categoria(categoria)
                .unidadMedida(unidad)
                .stockMinimo(10)
                .stockActual(new BigDecimal("5.000"))
                .costoPromedio(new BigDecimal("100.0000"))
                .activo(true)
                .build();
        PageRequest pageable = PageRequest.of(0, 10, Sort.by("codigo"));
        when(productoRepository.buscarExistencias(null, null, pageable))
                .thenReturn(new PageImpl<>(List.of(producto), pageable, 1));

        PageResponse<ExistenciaResponse> response =
                inventarioService.listarExistencias(null, null, pageable);

        assertThat(response.content()).hasSize(1);
        ExistenciaResponse existencia = response.content().get(0);
        assertThat(existencia.valorTotal()).isEqualByComparingTo("500.0000");
        assertThat(existencia.bajoMinimo()).isTrue();
        assertThat(existencia.activo()).isTrue();
    }

    @Test
    void existenciasRechazaCampoDeOrdenamientoNoPermitido() {
        PageRequest pageable = PageRequest.of(0, 10, Sort.by("valorTotal"));

        assertThatThrownBy(() -> inventarioService.listarExistencias(null, null, pageable))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getFieldErrors()).containsKey("sort"));
    }

    @Test
    void ingresoConFechaAnteriorAlUltimoMovimientoSeRechaza() {
        Producto producto = producto(1L, "CEM-001", "Cemento", "10.000", "100.0000");
        when(productoRepository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(producto));
        when(proveedorRepository.findById(1L)).thenReturn(Optional.of(proveedor(1L)));
        when(movimientoRepository.findUltimaFechaMovimientoProducto(1L)).thenReturn(fecha.plusDays(1));

        assertThatThrownBy(() -> inventarioService.registrarIngreso(
                ingresoRequest(new BigDecimal("10.000"), new BigDecimal("120.0000"))))
                .isInstanceOf(ValidationException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors()).containsKey("fecha"));
        assertThat(producto.getStockActual()).isEqualByComparingTo("10.000");
        verify(movimientoRepository, never()).save(any(Movimiento.class));
    }

    @Test
    void salidaConFechaFuturaSeRechaza() {
        Producto producto = producto(1L, "CEM-001", "Cemento", "10.000", "110.0000");
        when(productoRepository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(producto));
        SalidaRequest request = salidaRequest(new BigDecimal("5.000"));
        request.setFecha(LocalDate.now().plusDays(1));

        assertThatThrownBy(() -> inventarioService.registrarSalida(request))
                .isInstanceOf(ValidationException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors()).containsKey("fecha"));
        assertThat(producto.getStockActual()).isEqualByComparingTo("10.000");
        verify(movimientoRepository, never()).save(any(Movimiento.class));
    }

    private Producto producto(Long id, String codigo, String descripcion,
                              String stock, String costo) {
        return Producto.builder()
                .id(id)
                .codigo(codigo)
                .descripcion(descripcion)
                .stockMinimo(0)
                .stockActual(new BigDecimal(stock))
                .costoPromedio(new BigDecimal(costo))
                .activo(true)
                .build();
    }

    private Proveedor proveedor(Long id) {
        return Proveedor.builder()
                .id(id)
                .ruc("20123456789")
                .razonSocial("Proveedor de prueba")
                .activo(true)
                .build();
    }

    private Movimiento movimiento(Long id, TipoMovimiento tipo, Producto producto,
                                  String cantidad, String costoUnitario) {
        Movimiento movimiento = Movimiento.builder()
                .id(id)
                .tipo(tipo)
                .motivo(tipo == TipoMovimiento.INGRESO
                        ? MotivoMovimiento.COMPRA
                        : MotivoMovimiento.DESPACHO_OBRA)
                .fecha(fecha)
                .estado(EstadoMovimiento.REGISTRADO)
                .usuario(usuario)
                .build();
        BigDecimal cantidadDecimal = new BigDecimal(cantidad);
        BigDecimal costoDecimal = new BigDecimal(costoUnitario);
        movimiento.agregarDetalle(MovimientoDetalle.builder()
                .id(1L)
                .producto(producto)
                .cantidad(cantidadDecimal)
                .costoUnitario(costoDecimal)
                .subtotal(cantidadDecimal.multiply(costoDecimal)
                        .setScale(4, RoundingMode.HALF_UP))
                .saldoCantidad(BigDecimal.ZERO.setScale(3))
                .saldoCostoPromedio(BigDecimal.ZERO.setScale(4))
                .build());
        return movimiento;
    }

    private IngresoRequest ingresoRequest(BigDecimal cantidad, BigDecimal costoUnitario) {
        IngresoRequest request = new IngresoRequest();
        request.setFecha(fecha);
        request.setProveedorId(1L);
        request.setTipoDocumento(TipoDocumento.FACTURA);
        request.setNumeroDocumento("F001-123");
        request.setMotivo(MotivoMovimiento.COMPRA);
        request.setDetalles(List.of(new IngresoDetalleRequest(1L, cantidad, costoUnitario)));
        return request;
    }

    private SalidaRequest salidaRequest(BigDecimal cantidad) {
        SalidaRequest request = new SalidaRequest();
        request.setFecha(fecha);
        request.setMotivo(MotivoMovimiento.DESPACHO_OBRA);
        request.setDestino("Obra A");
        request.setDetalles(List.of(new SalidaDetalleRequest(1L, cantidad)));
        return request;
    }

    private SaldoInicialRequest saldoInicialRequest(BigDecimal cantidad, BigDecimal costoUnitario) {
        SaldoInicialRequest request = new SaldoInicialRequest();
        request.setFecha(fecha);
        request.setDetalles(List.of(new SaldoInicialDetalleRequest(1L, cantidad, costoUnitario)));
        return request;
    }
}
