package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.request.ProductoRequest;
import com.aisa.almacenapi.dto.response.PageResponse;
import com.aisa.almacenapi.dto.response.ProductoResponse;
import org.springframework.data.domain.Pageable;

public interface ProductoService {

    PageResponse<ProductoResponse> listar(String q, boolean soloActivos, Pageable pageable);

    ProductoResponse obtener(Long id);

    ProductoResponse crear(ProductoRequest request);

    ProductoResponse actualizar(Long id, ProductoRequest request);

    ProductoResponse activar(Long id);

    void desactivar(Long id);
}
