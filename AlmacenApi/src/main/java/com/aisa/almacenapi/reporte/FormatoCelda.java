package com.aisa.almacenapi.reporte;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Convierte el valor de una celda en texto, con el formato peruano usado en las pantallas. */
final class FormatoCelda {

    static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private FormatoCelda() {
    }

    static String texto(Object valor, Reporte.TipoDato tipo) {
        if (valor == null) {
            return "";
        }
        if (valor instanceof LocalDate fecha) {
            return FECHA.format(fecha);
        }
        if (valor instanceof BigDecimal numero) {
            return switch (tipo) {
                case CANTIDAD -> numero(numero, 3, false);
                case COSTO -> "S/ " + numero(numero, 4, true);
                case MONEDA -> "S/ " + numero(numero, 2, true);
                default -> numero.toPlainString();
            };
        }
        return valor.toString();
    }

    /** Con {@code fijos} siempre muestra los decimales; si no, solo los necesarios. */
    private static String numero(BigDecimal numero, int decimales, boolean fijos) {
        DecimalFormatSymbols simbolos = DecimalFormatSymbols.getInstance(Locale.US);
        String patron = "#,##0." + (fijos ? "0".repeat(decimales) : "#".repeat(decimales));
        DecimalFormat formato = new DecimalFormat(patron, simbolos);
        return formato.format(numero.setScale(decimales, RoundingMode.HALF_UP));
    }
}
