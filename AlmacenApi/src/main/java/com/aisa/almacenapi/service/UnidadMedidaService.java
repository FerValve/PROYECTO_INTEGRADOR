package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.response.PageResponse;
import com.aisa.almacenapi.dto.response.UnidadMedidaResponse;
import org.springframework.data.domain.Pageable;

public interface UnidadMedidaService {

    PageResponse<UnidadMedidaResponse> listar(boolean soloActivas, Pageable pageable);
}
