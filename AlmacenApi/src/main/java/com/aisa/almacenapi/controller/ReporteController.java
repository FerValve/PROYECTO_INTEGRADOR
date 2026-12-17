package com.aisa.almacenapi.controller;

import com.aisa.almacenapi.entity.enums.EstadoMovimiento;
import com.aisa.almacenapi.entity.enums.MotivoMovimiento;
import com.aisa.almacenapi.entity.enums.TipoMovimiento;
import com.aisa.almacenapi.reporte.AgrupacionMovimientos;
import com.aisa.almacenapi.reporte.FormatoReporte;
import com.aisa.almacenapi.reporte.Reporte;
import com.aisa.almacenapi.reporte.ReporteExporter;
import com.aisa.almacenapi.service.ReporteService;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Descarga de reportes en PDF o Excel (HU-12). Solo para el rol ADMINISTRADOR (ver SecurityConfig). */
@RestController
@RequestMapping("/api/reportes")
public class ReporteController {

    private final ReporteService reporteService;
    private final Map<FormatoReporte, ReporteExporter> exportadores = new EnumMap<>(FormatoReporte.class);

    public ReporteController(ReporteService reporteService, List<ReporteExporter> exportadores) {
        this.reporteService = reporteService;
        exportadores.forEach(exportador -> this.exportadores.put(exportador.formato(), exportador));
    }

    @GetMapping("/existencias")
    public ResponseEntity<byte[]> existencias(
            @RequestParam FormatoReporte formato,
            @RequestParam(required = false) Long categoriaId) {
        return descargar(reporteService.existencias(categoriaId), formato);
    }

    @GetMapping("/movimientos")
    public ResponseEntity<byte[]> movimientos(
            @RequestParam FormatoReporte formato,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta,
            @RequestParam(required = false) TipoMovimiento tipo,
            @RequestParam(required = false) EstadoMovimiento estado,
            @RequestParam(required = false) Long proveedorId,
            @RequestParam(required = false) MotivoMovimiento motivo,
            @RequestParam(required = false) AgrupacionMovimientos agrupacion) {
        return descargar(reporteService.movimientos(
                fechaDesde, fechaHasta, tipo, estado, proveedorId, motivo, agrupacion), formato);
    }

    @GetMapping("/kardex")
    public ResponseEntity<byte[]> kardex(
            @RequestParam FormatoReporte formato,
            @RequestParam Long productoId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta) {
        return descargar(reporteService.kardex(productoId, fechaDesde, fechaHasta), formato);
    }

    private ResponseEntity<byte[]> descargar(Reporte reporte, FormatoReporte formato) {
        byte[] contenido = exportadores.get(formato).exportar(reporte);
        String nombre = reporte.nombreArchivo() + "." + formato.getExtension();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(formato.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(nombre, StandardCharsets.UTF_8).build().toString())
                .body(contenido);
    }
}
