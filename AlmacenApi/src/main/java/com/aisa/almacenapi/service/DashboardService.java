package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.response.DashboardResponse;

public interface DashboardService {

    /**
     * Arma la pantalla principal.
     *
     * @param incluirIndicadores true para el Administrador: agrega el valor del inventario
     *                           y los movimientos del mes
     */
    DashboardResponse obtener(boolean incluirIndicadores);
}
