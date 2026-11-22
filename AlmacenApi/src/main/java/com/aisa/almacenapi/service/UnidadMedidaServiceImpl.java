package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.response.PageResponse;
import com.aisa.almacenapi.dto.response.UnidadMedidaResponse;
import com.aisa.almacenapi.entity.UnidadMedida;
import com.aisa.almacenapi.repository.UnidadMedidaRepository;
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

    @Override
    public PageResponse<UnidadMedidaResponse> listar(boolean soloActivas, Pageable pageable) {
        Page<UnidadMedida> page = soloActivas
                ? unidadMedidaRepository.findByActivoTrue(pageable)
                : unidadMedidaRepository.findAll(pageable);
        return PageResponse.of(page, this::toResponse);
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
