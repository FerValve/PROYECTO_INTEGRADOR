package com.aisa.almacenapi.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aisa.almacenapi.dto.request.CategoriaRequest;
import com.aisa.almacenapi.dto.response.CategoriaResponse;
import com.aisa.almacenapi.dto.response.ProductoResponse;
import com.aisa.almacenapi.dto.response.ProveedorResponse;
import com.aisa.almacenapi.entity.Categoria;
import com.aisa.almacenapi.entity.Producto;
import com.aisa.almacenapi.entity.Proveedor;
import com.aisa.almacenapi.entity.UnidadMedida;
import com.aisa.almacenapi.exception.ConflictException;
import com.aisa.almacenapi.exception.DuplicateResourceException;
import com.aisa.almacenapi.repository.CategoriaRepository;
import com.aisa.almacenapi.repository.ProductoRepository;
import com.aisa.almacenapi.repository.ProveedorRepository;
import com.aisa.almacenapi.repository.UnidadMedidaRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CatalogoServiceImplTest {

    @Mock
    private CategoriaRepository categoriaRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private ProveedorRepository proveedorRepository;

    @Mock
    private UnidadMedidaRepository unidadMedidaRepository;

    private CategoriaServiceImpl categoriaService;
    private ProductoServiceImpl productoService;
    private ProveedorServiceImpl proveedorService;

    @BeforeEach
    void setUp() {
        categoriaService = new CategoriaServiceImpl(categoriaRepository, productoRepository);
        productoService = new ProductoServiceImpl(
                productoRepository, categoriaRepository, unidadMedidaRepository);
        proveedorService = new ProveedorServiceImpl(proveedorRepository);
    }

    @Test
    void crearCategoriaConCodigoIngresado() {
        when(categoriaRepository.findByCodigoIgnoreCase("CAT-001")).thenReturn(Optional.empty());
        when(categoriaRepository.findByNombreIgnoreCase("Herramientas")).thenReturn(Optional.empty());
        when(categoriaRepository.save(any(Categoria.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CategoriaResponse response = categoriaService.crear(
                new CategoriaRequest("CAT-001", "Herramientas", null));

        assertThat(response.codigo()).isEqualTo("CAT-001");
        assertThat(response.nombre()).isEqualTo("Herramientas");
    }

    @Test
    void crearCategoriaConCodigoDuplicado() {
        Categoria existente = Categoria.builder()
                .id(2L)
                .codigo("CAT-001")
                .nombre("Otra categoría")
                .activo(true)
                .build();
        when(categoriaRepository.findByCodigoIgnoreCase("CAT-001")).thenReturn(Optional.of(existente));

        DuplicateResourceException error = catchThrowableOfType(
                () -> categoriaService.crear(new CategoriaRequest("CAT-001", "Nueva", null)),
                DuplicateResourceException.class);

        assertThat(error).isNotNull();
        assertThat(error).hasMessage("Ya existe una categoría con el código 'CAT-001'");
        assertThat(error.getFieldErrors()).containsEntry("codigo",
                "Ya existe una categoría con el código 'CAT-001'");
    }

    @Test
    void editarCategoriaSinCambiarCodigoNoDuplica() {
        Categoria categoria = Categoria.builder()
                .id(7L)
                .codigo("CAT-007")
                .nombre("Herramientas")
                .descripcion("Original")
                .activo(true)
                .build();
        when(categoriaRepository.findById(7L)).thenReturn(Optional.of(categoria));
        when(categoriaRepository.findByCodigoIgnoreCase("CAT-007")).thenReturn(Optional.of(categoria));
        when(categoriaRepository.findByNombreIgnoreCase("Equipos")).thenReturn(Optional.empty());
        when(categoriaRepository.save(categoria)).thenAnswer(invocation -> invocation.getArgument(0));

        CategoriaResponse response = categoriaService.actualizar(
                7L, new CategoriaRequest("CAT-007", "Equipos", "Actualizada"));

        assertThat(categoria.getCodigo()).isEqualTo("CAT-007");
        assertThat(response.codigo()).isEqualTo("CAT-007");
        assertThat(response.nombre()).isEqualTo("Equipos");
    }

    @Test
    void reactivarCategoriaInactiva() {
        Categoria categoria = Categoria.builder()
                .id(1L)
                .nombre("Herramientas")
                .activo(false)
                .build();
        when(categoriaRepository.findById(1L)).thenReturn(Optional.of(categoria));
        when(categoriaRepository.save(categoria)).thenAnswer(invocation -> invocation.getArgument(0));

        CategoriaResponse response = categoriaService.activar(1L);

        assertThat(categoria.isActivo()).isTrue();
        assertThat(response.activo()).isTrue();
        verify(categoriaRepository).save(categoria);
    }

    @Test
    void reactivarCategoriaYaActiva() {
        Categoria categoria = Categoria.builder()
                .id(1L)
                .nombre("Herramientas")
                .activo(true)
                .build();
        when(categoriaRepository.findById(1L)).thenReturn(Optional.of(categoria));

        assertThatThrownBy(() -> categoriaService.activar(1L))
                .isInstanceOf(ConflictException.class)
                .hasMessage("La categoría ya está activa");

        verify(categoriaRepository, never()).save(any(Categoria.class));
    }

    @Test
    void reactivarProductoConCategoriaActiva() {
        Categoria categoria = Categoria.builder()
                .id(3L)
                .nombre("Herramientas")
                .activo(true)
                .build();
        UnidadMedida unidad = UnidadMedida.builder()
                .id(4L)
                .nombre("Unidad")
                .abreviatura("UND")
                .activo(true)
                .build();
        Producto producto = Producto.builder()
                .id(2L)
                .codigo("PROD-001")
                .descripcion("Taladro")
                .categoria(categoria)
                .unidadMedida(unidad)
                .stockActual(new BigDecimal("12.500"))
                .costoPromedio(new BigDecimal("45.7500"))
                .activo(false)
                .build();
        when(productoRepository.findById(2L)).thenReturn(Optional.of(producto));
        when(productoRepository.save(producto)).thenAnswer(invocation -> invocation.getArgument(0));

        ProductoResponse response = productoService.activar(2L);

        assertThat(producto.isActivo()).isTrue();
        assertThat(response.activo()).isTrue();
        assertThat(response.stockActual()).isEqualByComparingTo("12.500");
        assertThat(response.costoPromedio()).isEqualByComparingTo("45.7500");
        verify(productoRepository).save(producto);
    }

    @Test
    void reactivarProductoConCategoriaInactiva() {
        Categoria categoria = Categoria.builder()
                .id(3L)
                .nombre("Herramientas")
                .activo(false)
                .build();
        Producto producto = Producto.builder()
                .id(2L)
                .codigo("PROD-001")
                .descripcion("Taladro")
                .categoria(categoria)
                .activo(false)
                .build();
        when(productoRepository.findById(2L)).thenReturn(Optional.of(producto));

        assertThatThrownBy(() -> productoService.activar(2L))
                .isInstanceOf(ConflictException.class)
                .hasMessage("No se puede activar: la categoría del producto está inactiva");

        assertThat(producto.isActivo()).isFalse();
        verify(productoRepository, never()).save(any(Producto.class));
    }

    @Test
    void reactivarProveedor() {
        Proveedor proveedor = Proveedor.builder()
                .id(5L)
                .ruc("20123456789")
                .razonSocial("Proveedor SAC")
                .activo(false)
                .build();
        when(proveedorRepository.findById(5L)).thenReturn(Optional.of(proveedor));
        when(proveedorRepository.save(proveedor)).thenAnswer(invocation -> invocation.getArgument(0));

        ProveedorResponse response = proveedorService.activar(5L);

        assertThat(proveedor.isActivo()).isTrue();
        assertThat(response.activo()).isTrue();
        verify(proveedorRepository).save(proveedor);
    }

}
