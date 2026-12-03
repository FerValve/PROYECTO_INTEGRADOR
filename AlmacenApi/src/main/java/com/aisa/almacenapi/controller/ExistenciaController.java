package com.aisa.almacenapi.controller;

import com.aisa.almacenapi.dto.response.ExistenciaResponse;
import com.aisa.almacenapi.dto.response.PageResponse;
import com.aisa.almacenapi.service.InventarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/existencias")
@RequiredArgsConstructor
public class ExistenciaController {

    private final InventarioService inventarioService;

    @GetMapping
    public PageResponse<ExistenciaResponse> listar(
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) String q,
            @PageableDefault(size = 10, sort = "codigo") Pageable pageable) {
        return inventarioService.listarExistencias(categoriaId, q, pageable);
    }
}
