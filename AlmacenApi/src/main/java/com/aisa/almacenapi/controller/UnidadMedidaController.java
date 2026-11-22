package com.aisa.almacenapi.controller;

import com.aisa.almacenapi.dto.response.PageResponse;
import com.aisa.almacenapi.dto.response.UnidadMedidaResponse;
import com.aisa.almacenapi.service.UnidadMedidaService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/unidades-medida")
@RequiredArgsConstructor
public class UnidadMedidaController {

    private final UnidadMedidaService unidadMedidaService;

    @GetMapping
    public PageResponse<UnidadMedidaResponse> listar(
            @RequestParam(defaultValue = "false") boolean soloActivas,
            @PageableDefault(size = 100, sort = "id") Pageable pageable) {
        return unidadMedidaService.listar(soloActivas, pageable);
    }
}
