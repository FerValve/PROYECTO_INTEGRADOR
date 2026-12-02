package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.request.CategoriaRequest;
import com.aisa.almacenapi.dto.response.CategoriaResponse;
import com.aisa.almacenapi.dto.response.PageResponse;
import org.springframework.data.domain.Pageable;

public interface CategoriaService {

    PageResponse<CategoriaResponse> listar(boolean soloActivas, Pageable pageable);

    CategoriaResponse obtener(Long id);

    CategoriaResponse crear(CategoriaRequest request);

    CategoriaResponse actualizar(Long id, CategoriaRequest request);

    CategoriaResponse activar(Long id);

    void desactivar(Long id);
}
