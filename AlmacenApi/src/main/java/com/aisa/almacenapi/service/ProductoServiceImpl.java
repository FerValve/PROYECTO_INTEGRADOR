package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.request.ProductoRequest;
import com.aisa.almacenapi.dto.response.PageResponse;
import com.aisa.almacenapi.dto.response.ProductoResponse;
import com.aisa.almacenapi.entity.Categoria;
import com.aisa.almacenapi.entity.Producto;
import com.aisa.almacenapi.entity.UnidadMedida;
import com.aisa.almacenapi.exception.BadRequestException;
import com.aisa.almacenapi.exception.ConflictException;
import com.aisa.almacenapi.exception.DuplicateResourceException;
import com.aisa.almacenapi.exception.ResourceNotFoundException;
import com.aisa.almacenapi.repository.CategoriaRepository;
import com.aisa.almacenapi.repository.ProductoRepository;
import com.aisa.almacenapi.repository.UnidadMedidaRepository;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ProductoServiceImpl implements ProductoService {

    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;
    private final UnidadMedidaRepository unidadMedidaRepository;

    @Override
    public PageResponse<ProductoResponse> listar(String q, boolean soloActivos, Pageable pageable) {
        String termino = (q == null || q.trim().isEmpty()) ? null : q.trim();
        Page<Producto> page = productoRepository.buscar(termino, soloActivos, pageable);
        return PageResponse.of(page, this::toResponse);
    }

    @Override
    public ProductoResponse obtener(Long id) {
        return toResponse(findProducto(id));
    }

    @Override
    @Transactional
    public ProductoResponse crear(ProductoRequest request) {
        String codigo = request.getCodigo().trim();
        validarCodigoUnico(codigo, null);
        Categoria categoria = findCategoriaActiva(request.getCategoriaId());
        UnidadMedida unidad = findUnidadActiva(request.getUnidadMedidaId());

        Producto producto = productoRepository.save(Producto.builder()
                .codigo(codigo)
                .descripcion(request.getDescripcion())
                .categoria(categoria)
                .unidadMedida(unidad)
                .stockMinimo(request.getStockMinimo())
                .stockActual(BigDecimal.ZERO)
                .costoPromedio(BigDecimal.ZERO)
                .activo(true)
                .build());
        return toResponse(producto);
    }

    @Override
    @Transactional
    public ProductoResponse actualizar(Long id, ProductoRequest request) {
        Producto producto = findProducto(id);
        String codigo = request.getCodigo().trim();
        validarCodigoUnico(codigo, id);
        Categoria categoria = findCategoriaActiva(request.getCategoriaId());
        UnidadMedida unidad = findUnidadActiva(request.getUnidadMedidaId());

        producto.setCodigo(codigo);
        producto.setDescripcion(request.getDescripcion());
        producto.setCategoria(categoria);
        producto.setUnidadMedida(unidad);
        producto.setStockMinimo(request.getStockMinimo());
        return toResponse(productoRepository.save(producto));
    }

    @Override
    @Transactional
    public ProductoResponse activar(Long id) {
        Producto producto = findProducto(id);
        if (producto.isActivo()) {
            throw new ConflictException("El producto ya está activo");
        }
        Categoria categoria = producto.getCategoria();
        if (categoria == null || !categoria.isActivo()) {
            throw new ConflictException("No se puede activar: la categoría del producto está inactiva");
        }
        producto.setActivo(true);
        return toResponse(productoRepository.save(producto));
    }

    @Override
    @Transactional
    public void desactivar(Long id) {
        Producto producto = findProducto(id);
        producto.setActivo(false);
        productoRepository.save(producto);
    }

    private Producto findProducto(Long id) {
        return productoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con id " + id));
    }

    private void validarCodigoUnico(String codigo, Long idExcluido) {
        boolean repetido = productoRepository.findByCodigoIgnoreCase(codigo)
                .map(Producto::getId)
                .filter(id -> !id.equals(idExcluido))
                .isPresent();
        if (repetido) {
            throw new DuplicateResourceException("Ya existe un producto con el código '" + codigo + "'");
        }
    }

    private Categoria findCategoriaActiva(Long id) {
        Categoria categoria = categoriaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categoría no encontrada con id " + id));
        if (!categoria.isActivo()) {
            throw new BadRequestException("La categoría está inactiva");
        }
        return categoria;
    }

    private UnidadMedida findUnidadActiva(Long id) {
        UnidadMedida unidad = unidadMedidaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Unidad de medida no encontrada con id " + id));
        if (!unidad.isActivo()) {
            throw new BadRequestException("La unidad de medida está inactiva");
        }
        return unidad;
    }

    private ProductoResponse toResponse(Producto producto) {
        Categoria categoria = producto.getCategoria();
        UnidadMedida unidad = producto.getUnidadMedida();
        return new ProductoResponse(
                producto.getId(),
                producto.getCodigo(),
                producto.getDescripcion(),
                categoria != null ? categoria.getId() : null,
                categoria != null ? categoria.getCodigo() : null,
                categoria != null ? categoria.getNombre() : null,
                unidad != null ? unidad.getId() : null,
                unidad != null ? unidad.getNombre() : null,
                unidad != null ? unidad.getAbreviatura() : null,
                producto.getStockMinimo(),
                producto.getStockActual(),
                producto.getCostoPromedio(),
                producto.isActivo(),
                producto.getCreatedAt(),
                producto.getUpdatedAt()
        );
    }
}
