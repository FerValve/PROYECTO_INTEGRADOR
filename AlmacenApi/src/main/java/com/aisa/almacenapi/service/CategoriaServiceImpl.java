package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.request.CategoriaRequest;
import com.aisa.almacenapi.dto.response.CategoriaResponse;
import com.aisa.almacenapi.dto.response.PageResponse;
import com.aisa.almacenapi.entity.Categoria;
import com.aisa.almacenapi.exception.ConflictException;
import com.aisa.almacenapi.exception.DuplicateResourceException;
import com.aisa.almacenapi.exception.ResourceNotFoundException;
import com.aisa.almacenapi.repository.CategoriaRepository;
import com.aisa.almacenapi.repository.ProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CategoriaServiceImpl implements CategoriaService {

    private final CategoriaRepository categoriaRepository;
    private final ProductoRepository productoRepository;

    @Override
    public PageResponse<CategoriaResponse> listar(boolean soloActivas, Pageable pageable) {
        Page<Categoria> page = soloActivas
                ? categoriaRepository.findByActivoTrue(pageable)
                : categoriaRepository.findAll(pageable);
        return PageResponse.of(page, this::toResponse);
    }

    @Override
    public CategoriaResponse obtener(Long id) {
        return toResponse(findCategoria(id));
    }

    @Override
    @Transactional
    public CategoriaResponse crear(CategoriaRequest request) {
        String nombre = request.getNombre().trim();
        validarNombreUnico(nombre, null);

        Categoria categoria = categoriaRepository.save(Categoria.builder()
                .nombre(nombre)
                .descripcion(request.getDescripcion())
                .activo(true)
                .build());
        return toResponse(categoria);
    }

    @Override
    @Transactional
    public CategoriaResponse actualizar(Long id, CategoriaRequest request) {
        Categoria categoria = findCategoria(id);
        String nombre = request.getNombre().trim();
        validarNombreUnico(nombre, id);

        categoria.setNombre(nombre);
        categoria.setDescripcion(request.getDescripcion());
        return toResponse(categoriaRepository.save(categoria));
    }

    @Override
    @Transactional
    public void desactivar(Long id) {
        Categoria categoria = findCategoria(id);
        if (productoRepository.existsByCategoriaIdAndActivoTrue(id)) {
            throw new ConflictException("No se puede desactivar la categoría '" + categoria.getNombre()
                    + "' porque tiene productos activos");
        }
        categoria.setActivo(false);
        categoriaRepository.save(categoria);
    }

    private Categoria findCategoria(Long id) {
        return categoriaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categoría no encontrada con id " + id));
    }

    private void validarNombreUnico(String nombre, Long idExcluido) {
        boolean repetido = categoriaRepository.findByNombreIgnoreCase(nombre)
                .map(Categoria::getId)
                .filter(id -> !id.equals(idExcluido))
                .isPresent();
        if (repetido) {
            throw new DuplicateResourceException("Ya existe una categoría con el nombre '" + nombre + "'");
        }
    }

    private CategoriaResponse toResponse(Categoria categoria) {
        return new CategoriaResponse(
                categoria.getId(),
                categoria.getNombre(),
                categoria.getDescripcion(),
                categoria.isActivo(),
                categoria.getCreatedAt(),
                categoria.getUpdatedAt()
        );
    }
}
