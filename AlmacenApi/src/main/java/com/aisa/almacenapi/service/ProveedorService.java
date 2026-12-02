package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.request.ProveedorRequest;
import com.aisa.almacenapi.dto.response.PageResponse;
import com.aisa.almacenapi.dto.response.ProveedorResponse;
import org.springframework.data.domain.Pageable;

public interface ProveedorService {

    PageResponse<ProveedorResponse> listar(boolean soloActivos, Pageable pageable);

    ProveedorResponse obtener(Long id);

    ProveedorResponse crear(ProveedorRequest request);

    ProveedorResponse actualizar(Long id, ProveedorRequest request);

    ProveedorResponse activar(Long id);

    void desactivar(Long id);
}
