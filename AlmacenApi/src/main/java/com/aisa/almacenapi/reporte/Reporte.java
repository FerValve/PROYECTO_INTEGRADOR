package com.aisa.almacenapi.reporte;

import java.util.List;

/**
 * Reporte tabular independiente del formato de salida (PDF o Excel).
 * Los servicios lo arman con los datos y los exportadores solo lo dibujan.
 *
 * @param titulo        título que encabeza el documento
 * @param nombreArchivo nombre del archivo sin extensión
 * @param cabecera      datos generales (empresa, periodo, filtros) en pares etiqueta/valor
 * @param grupos        encabezados agrupados sobre las columnas; vacío si no hay
 * @param columnas      columnas de la tabla
 * @param filas         filas de datos, subtotales y totales
 * @param notas         aclaraciones que se imprimen debajo de la tabla
 * @param horizontal    {@code true} para imprimir la hoja en horizontal
 */
public record Reporte(
        String titulo,
        String nombreArchivo,
        List<Dato> cabecera,
        List<Grupo> grupos,
        List<Columna> columnas,
        List<Fila> filas,
        List<String> notas,
        boolean horizontal
) {

    public record Dato(String etiqueta, String valor) {
    }

    /** Encabezado que abarca varias columnas seguidas, como "Entradas" en el kardex. */
    public record Grupo(String titulo, int columnas) {
    }

    /** {@code ancho} es relativo: se reparte proporcionalmente entre las columnas. */
    public record Columna(String titulo, TipoDato tipo, float ancho) {
    }

    /** Cada celda es un {@code String}, {@code BigDecimal}, {@code LocalDate} o {@code null}. */
    public record Fila(List<Object> celdas, EstiloFila estilo) {
    }

    public enum TipoDato {
        TEXTO,
        FECHA,
        /** Cantidades de stock: 3 decimales. */
        CANTIDAD,
        /** Costos unitarios: 4 decimales. */
        COSTO,
        /** Importes en soles: 2 decimales. */
        MONEDA
    }

    public enum EstiloFila {
        NORMAL,
        /** Movimiento anulado: texto gris. */
        ANULADA,
        /** Producto en o bajo su stock mínimo: fondo rojo claro. */
        ALERTA,
        /** Reversión por anulación en el kardex: fondo ámbar. */
        REVERSION,
        /** Fila informativa, como el saldo anterior del kardex: fondo gris claro. */
        DESTACADA,
        SUBTOTAL,
        TOTAL
    }
}
