package com.aisa.almacenapi.controller;

import com.aisa.almacenapi.dto.response.KardexResponse;
import com.aisa.almacenapi.service.KardexService;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** HU-11: kardex valorizado a costo promedio (Formato 13.1 de la SUNAT). Solo Administrador. */
@RestController
@RequestMapping("/api/kardex")
@RequiredArgsConstructor
public class KardexController {

    private final KardexService kardexService;

    @GetMapping
    public KardexResponse generar(
            @RequestParam Long productoId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta) {
        return kardexService.generar(productoId, fechaDesde, fechaHasta);
    }
}
