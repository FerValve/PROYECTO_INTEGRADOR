package com.aisa.almacenapi.reporte;

/** Cómo se agrupan las filas del reporte de movimientos, cada grupo con su subtotal. */
public enum AgrupacionMovimientos {
    /** Lista cronológica, con un total por tipo de movimiento. */
    NINGUNA,
    /** Solo ingresos, agrupados por proveedor. */
    PROVEEDOR,
    /** Solo salidas, agrupadas por motivo. */
    MOTIVO
}
