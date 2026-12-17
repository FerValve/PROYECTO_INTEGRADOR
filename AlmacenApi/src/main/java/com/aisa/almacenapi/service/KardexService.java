package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.response.KardexResponse;
import java.time.LocalDate;

public interface KardexService {

    /**
     * Genera el kardex valorizado a costo promedio de un producto entre dos fechas.
     * Si no se indican fechas, usa desde el primer día del mes actual hasta hoy.
     */
    KardexResponse generar(Long productoId, LocalDate fechaDesde, LocalDate fechaHasta);
}
