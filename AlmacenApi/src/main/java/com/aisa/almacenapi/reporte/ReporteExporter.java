package com.aisa.almacenapi.reporte;

public interface ReporteExporter {

    FormatoReporte formato();

    byte[] exportar(Reporte reporte);
}
