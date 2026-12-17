package com.aisa.almacenapi.entity.enums;

/**
 * Motivo del movimiento y su tipo de operación según la Tabla 12 de la SUNAT,
 * usado en el kardex (Formato 13.1). El mapeo debe validarse con el contador de AISA.
 */
public enum MotivoMovimiento {
    SALDO_INICIAL("16", "Saldo inicial"),
    COMPRA("02", "Compra"),
    DEVOLUCION("05", "Devolución recibida"),
    DESPACHO_OBRA("10", "Salida a producción"),
    CONSUMO_INTERNO("99", "Otros"),
    MERMA("13", "Mermas");

    private final String codigoSunat;
    private final String descripcionSunat;

    MotivoMovimiento(String codigoSunat, String descripcionSunat) {
        this.codigoSunat = codigoSunat;
        this.descripcionSunat = descripcionSunat;
    }

    public String getCodigoSunat() {
        return codigoSunat;
    }

    public String getDescripcionSunat() {
        return descripcionSunat;
    }
}
