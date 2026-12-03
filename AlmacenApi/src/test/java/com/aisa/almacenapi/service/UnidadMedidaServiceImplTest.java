package com.aisa.almacenapi.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aisa.almacenapi.dto.request.UnidadMedidaRequest;
import com.aisa.almacenapi.dto.response.UnidadMedidaResponse;
import com.aisa.almacenapi.entity.UnidadMedida;
import com.aisa.almacenapi.exception.ConflictException;
import com.aisa.almacenapi.exception.DuplicateResourceException;
import com.aisa.almacenapi.repository.ProductoRepository;
import com.aisa.almacenapi.repository.UnidadMedidaRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UnidadMedidaServiceImplTest {

    @Mock
    private UnidadMedidaRepository unidadMedidaRepository;

    @Mock
    private ProductoRepository productoRepository;

    private UnidadMedidaServiceImpl unidadMedidaService;

    @BeforeEach
    void setUp() {
        unidadMedidaService = new UnidadMedidaServiceImpl(unidadMedidaRepository, productoRepository);
    }

    @Test
    void crearUnidadRecortaElNombre() {
        when(unidadMedidaRepository.findByNombreIgnoreCase("Caja")).thenReturn(Optional.empty());
        when(unidadMedidaRepository.save(any(UnidadMedida.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UnidadMedidaResponse response = unidadMedidaService.crear(new UnidadMedidaRequest("  Caja  "));

        assertThat(response.nombre()).isEqualTo("Caja");
        assertThat(response.activo()).isTrue();
    }

    @Test
    void crearUnidadDuplicada() {
        UnidadMedida existente = UnidadMedida.builder()
                .id(2L)
                .nombre("kilo")
                .activo(true)
                .build();
        when(unidadMedidaRepository.findByNombreIgnoreCase("Kilo")).thenReturn(Optional.of(existente));

        DuplicateResourceException error = catchThrowableOfType(
                () -> unidadMedidaService.crear(new UnidadMedidaRequest("Kilo")),
                DuplicateResourceException.class);

        assertThat(error).isNotNull();
        assertThat(error).hasMessage("Ya existe una unidad de medida con el nombre 'Kilo'");
        assertThat(error.getFieldErrors()).containsEntry("nombre",
                "Ya existe una unidad de medida con el nombre 'Kilo'");
    }

    @Test
    void eliminarUnidadEnUso() {
        UnidadMedida unidad = UnidadMedida.builder()
                .id(3L)
                .nombre("kilo")
                .activo(true)
                .build();
        when(unidadMedidaRepository.findById(3L)).thenReturn(Optional.of(unidad));
        when(productoRepository.existsByUnidadMedidaId(3L)).thenReturn(true);

        ConflictException error = catchThrowableOfType(
                () -> unidadMedidaService.eliminar(3L),
                ConflictException.class);

        assertThat(error).isNotNull();
        assertThat(error).hasMessage("No se puede eliminar: hay productos que usan esta unidad");
        verify(unidadMedidaRepository, never()).delete(any());
    }

    @Test
    void eliminarUnidadLibre() {
        UnidadMedida unidad = UnidadMedida.builder()
                .id(4L)
                .nombre("caja")
                .activo(true)
                .build();
        when(unidadMedidaRepository.findById(4L)).thenReturn(Optional.of(unidad));
        when(productoRepository.existsByUnidadMedidaId(4L)).thenReturn(false);

        unidadMedidaService.eliminar(4L);

        verify(unidadMedidaRepository).delete(unidad);
    }
}
