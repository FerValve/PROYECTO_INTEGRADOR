package com.aisa.almacenapi.entity.enums;

/** Tipo de comprobante de pago o documento según la Tabla 10 de la SUNAT. */
public enum TipoDocumento {
    FACTURA("01", "Factura"),
    GUIA_REMISION("09", "Guía de remisión - Remitente");

    /** Código para documentos internos sin comprobante (vales de salida, saldo inicial). */
    public static final String CODIGO_OTROS = "00";
    public static final String DESCRIPCION_OTROS = "Otros";

    private final String codigoSunat;
    private final String descripcionSunat;

    TipoDocumento(String codigoSunat, String descripcionSunat) {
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
