package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.request.UnidadMedidaRequest;
import com.aisa.almacenapi.dto.response.PageResponse;
import com.aisa.almacenapi.dto.response.UnidadMedidaResponse;
import com.aisa.almacenapi.entity.UnidadMedida;
import com.aisa.almacenapi.exception.ConflictException;
import com.aisa.almacenapi.exception.DuplicateResourceException;
import com.aisa.almacenapi.exception.ResourceNotFoundException;
import com.aisa.almacenapi.repository.ProductoRepository;
import com.aisa.almacenapi.repository.UnidadMedidaRepository;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class UnidadMedidaServiceImpl implements UnidadMedidaService {

    private final UnidadMedidaRepository unidadMedidaRepository;
    private final ProductoRepository productoRepository;

    @Override
    public PageResponse<UnidadMedidaResponse> listar(boolean soloActivas, Pageable pageable) {
        Page<UnidadMedida> page = soloActivas
                ? unidadMedidaRepository.findByActivoTrue(pageable)
                : unidadMedidaRepository.findAll(pageable);
        return PageResponse.of(page, this::toResponse);
    }

    @Override
    @Transactional
    public UnidadMedidaResponse crear(UnidadMedidaRequest request) {
        String nombre = request.getNombre().trim();
        if (unidadMedidaRepository.findByNombreIgnoreCase(nombre).isPresent()) {
            String mensaje = "Ya existe una unidad de medida con el nombre '" + nombre + "'";
            throw new DuplicateResourceException(mensaje, Map.of("nombre", mensaje));
        }

        UnidadMedida unidad = unidadMedidaRepository.save(UnidadMedida.builder()
                .nombre(nombre)
                .activo(true)
                .build());
        return toResponse(unidad);
    }

    @Override
    @Transactional
    public void eliminar(Long id) {
        UnidadMedida unidad = unidadMedidaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Unidad de medida no encontrada con id " + id));
        if (productoRepository.existsByUnidadMedidaId(id)) {
            throw new ConflictException("No se puede eliminar: hay productos que usan esta unidad");
        }
        unidadMedidaRepository.delete(unidad);
    }

    private UnidadMedidaResponse toResponse(UnidadMedida unidad) {
        return new UnidadMedidaResponse(
                unidad.getId(),
                unidad.getNombre(),
                unidad.getAbreviatura(),
                unidad.isActivo()
        );
    }
}
