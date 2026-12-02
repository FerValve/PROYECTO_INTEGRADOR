package com.aisa.almacenapi.controller;

import com.aisa.almacenapi.dto.request.AnulacionRequest;
import com.aisa.almacenapi.dto.request.IngresoRequest;
import com.aisa.almacenapi.dto.request.SalidaRequest;
import com.aisa.almacenapi.dto.request.SaldoInicialRequest;
import com.aisa.almacenapi.dto.response.MovimientoResponse;
import com.aisa.almacenapi.dto.response.MovimientoResumenResponse;
import com.aisa.almacenapi.dto.response.PageResponse;
import com.aisa.almacenapi.entity.enums.EstadoMovimiento;
import com.aisa.almacenapi.entity.enums.TipoMovimiento;
import com.aisa.almacenapi.service.InventarioService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/inventario")
@RequiredArgsConstructor
public class InventarioController {

    private final InventarioService inventarioService;

    @PostMapping("/saldo-inicial")
    public ResponseEntity<MovimientoResponse> registrarSaldoInicial(
            @Valid @RequestBody SaldoInicialRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(inventarioService.registrarSaldoInicial(request));
    }

    @PostMapping("/ingresos")
    public ResponseEntity<MovimientoResponse> registrarIngreso(
            @Valid @RequestBody IngresoRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(inventarioService.registrarIngreso(request));
    }

    @PostMapping("/salidas")
    public ResponseEntity<MovimientoResponse> registrarSalida(
            @Valid @RequestBody SalidaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(inventarioService.registrarSalida(request));
    }

    @GetMapping("/movimientos")
    public PageResponse<MovimientoResumenResponse> listarMovimientos(
            @RequestParam(required = false) TipoMovimiento tipo,
            @RequestParam(required = false) EstadoMovimiento estado,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta,
            @RequestParam(required = false) Long productoId,
            @PageableDefault(size = 10, sort = {"fecha", "id"}, direction = Sort.Direction.DESC)
            Pageable pageable) {
        return inventarioService.listarMovimientos(
                tipo, estado, fechaDesde, fechaHasta, productoId, pageable);
    }

    @GetMapping("/movimientos/{id}")
    public MovimientoResponse obtenerMovimiento(@PathVariable Long id) {
        return inventarioService.obtenerMovimiento(id);
    }

    @PostMapping("/movimientos/{id}/anular")
    public MovimientoResponse anular(@PathVariable Long id,
                                     @Valid @RequestBody AnulacionRequest request) {
        return inventarioService.anular(id, request);
    }
}
