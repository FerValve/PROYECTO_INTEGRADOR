package com.aisa.almacenapi.reporte;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

/**
 * Genera el reporte como hoja de Excel (.xlsx). Los importes y cantidades se guardan como
 * números, no como texto, para que contabilidad pueda sumarlos o filtrarlos.
 */
@Component
public class ExcelReporteExporter implements ReporteExporter {

    @Override
    public FormatoReporte formato() {
        return FormatoReporte.EXCEL;
    }

    @Override
    public byte[] exportar(Reporte reporte) {
        try (Workbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            Sheet hoja = libro.createSheet(WorkbookUtil.createSafeSheetName(reporte.titulo()));
            Estilos estilos = new Estilos(libro);
            List<Reporte.Columna> columnas = reporte.columnas();
            int ultimaColumna = columnas.size() - 1;
            int fila = 0;

            Row titulo = hoja.createRow(fila);
            celdaTexto(titulo, 0, reporte.titulo(), estilos.titulo);
            hoja.addMergedRegion(new CellRangeAddress(fila, fila, 0, Math.max(ultimaColumna, 1)));
            fila += 2;

            for (Reporte.Dato dato : reporte.cabecera()) {
                Row row = hoja.createRow(fila++);
                celdaTexto(row, 0, dato.etiqueta(), estilos.etiqueta);
                celdaTexto(row, 1, dato.valor(), null);
                if (ultimaColumna > 1) {
                    hoja.addMergedRegion(new CellRangeAddress(row.getRowNum(), row.getRowNum(), 1, ultimaColumna));
                }
            }
            fila++;

            if (!reporte.grupos().isEmpty()) {
                Row row = hoja.createRow(fila);
                int columna = 0;
                for (Reporte.Grupo grupo : reporte.grupos()) {
                    for (int i = 0; i < grupo.columnas(); i++) {
                        celdaTexto(row, columna + i, i == 0 ? grupo.titulo() : "", estilos.encabezado);
                    }
                    if (grupo.columnas() > 1) {
                        hoja.addMergedRegion(new CellRangeAddress(fila, fila, columna, columna + grupo.columnas() - 1));
                    }
                    columna += grupo.columnas();
                }
                fila++;
            }

            Row encabezado = hoja.createRow(fila);
            for (int i = 0; i < columnas.size(); i++) {
                celdaTexto(encabezado, i, columnas.get(i).titulo(), estilos.encabezado);
            }
            hoja.createFreezePane(0, fila + 1);
            fila++;

            for (Reporte.Fila datos : reporte.filas()) {
                Row row = hoja.createRow(fila++);
                for (int i = 0; i < columnas.size(); i++) {
                    Object valor = i < datos.celdas().size() ? datos.celdas().get(i) : null;
                    escribir(row.createCell(i), valor, estilos.de(datos.estilo(), columnas.get(i).tipo()));
                }
            }

            fila++;
            for (String nota : reporte.notas()) {
                celdaTexto(hoja.createRow(fila++), 0, nota, estilos.nota);
            }

            for (int i = 0; i < columnas.size(); i++) {
                // El ancho relativo de la columna se traduce a caracteres (1/256 de carácter en POI).
                int caracteres = Math.round(Math.max(columnas.get(i).ancho() * 6, 10));
                hoja.setColumnWidth(i, Math.min(caracteres, 60) * 256);
            }
            libro.write(salida);
            return salida.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo generar el Excel", e);
        }
    }

    private void escribir(Cell celda, Object valor, CellStyle estilo) {
        if (valor instanceof BigDecimal numero) {
            celda.setCellValue(numero.doubleValue());
        } else if (valor instanceof LocalDate fecha) {
            celda.setCellValue(fecha);
        } else if (valor != null) {
            celda.setCellValue(valor.toString());
        }
        celda.setCellStyle(estilo);
    }

    private void celdaTexto(Row row, int columna, String texto, CellStyle estilo) {
        Cell celda = row.createCell(columna);
        celda.setCellValue(texto);
        if (estilo != null) {
            celda.setCellStyle(estilo);
        }
    }

    /** Los estilos se crean una sola vez por libro: Excel admite un número limitado. */
    private static final class Estilos {

        private final Workbook libro;
        private final CellStyle titulo;
        private final CellStyle etiqueta;
        private final CellStyle encabezado;
        private final CellStyle nota;
        private final Map<Reporte.EstiloFila, Map<Reporte.TipoDato, CellStyle>> celdas =
                new EnumMap<>(Reporte.EstiloFila.class);

        Estilos(Workbook libro) {
            this.libro = libro;
            titulo = libro.createCellStyle();
            titulo.setFont(fuente(true, false, 14, IndexedColors.DARK_BLUE));

            etiqueta = libro.createCellStyle();
            etiqueta.setFont(fuente(true, false, 10, IndexedColors.GREY_50_PERCENT));

            encabezado = libro.createCellStyle();
            encabezado.setFont(fuente(true, false, 10, IndexedColors.BLACK));
            encabezado.setAlignment(HorizontalAlignment.CENTER);
            encabezado.setVerticalAlignment(VerticalAlignment.CENTER);
            encabezado.setWrapText(true);
            rellenar(encabezado, IndexedColors.GREY_25_PERCENT);
            bordes(encabezado);

            nota = libro.createCellStyle();
            nota.setFont(fuente(false, true, 9, IndexedColors.GREY_50_PERCENT));
        }

        CellStyle de(Reporte.EstiloFila estiloFila, Reporte.TipoDato tipo) {
            return celdas.computeIfAbsent(estiloFila, e -> new EnumMap<>(Reporte.TipoDato.class))
                    .computeIfAbsent(tipo, t -> crear(estiloFila, t));
        }

        private CellStyle crear(Reporte.EstiloFila estiloFila, Reporte.TipoDato tipo) {
            CellStyle estilo = libro.createCellStyle();
            bordes(estilo);
            short formato = libro.createDataFormat().getFormat(switch (tipo) {
                case FECHA -> "dd/mm/yyyy";
                case CANTIDAD -> "#,##0.000";
                case COSTO -> "#,##0.0000";
                case MONEDA -> "#,##0.00";
                case TEXTO -> "@";
            });
            estilo.setDataFormat(formato);
            boolean negrita = estiloFila == Reporte.EstiloFila.SUBTOTAL || estiloFila == Reporte.EstiloFila.TOTAL;
            boolean cursiva = estiloFila == Reporte.EstiloFila.ANULADA || estiloFila == Reporte.EstiloFila.DESTACADA;
            IndexedColors color = estiloFila == Reporte.EstiloFila.ANULADA
                    ? IndexedColors.GREY_50_PERCENT : IndexedColors.BLACK;
            estilo.setFont(fuente(negrita, cursiva, 10, color));
            switch (estiloFila) {
                case ALERTA -> rellenar(estilo, IndexedColors.ROSE);
                case REVERSION -> rellenar(estilo, IndexedColors.LIGHT_YELLOW);
                case DESTACADA, SUBTOTAL -> rellenar(estilo, IndexedColors.GREY_25_PERCENT);
                case TOTAL -> rellenar(estilo, IndexedColors.GREY_40_PERCENT);
                default -> {
                    // sin relleno
                }
            }
            return estilo;
        }

        private Font fuente(boolean negrita, boolean cursiva, int puntos, IndexedColors color) {
            Font fuente = libro.createFont();
            fuente.setBold(negrita);
            fuente.setItalic(cursiva);
            fuente.setFontHeightInPoints((short) puntos);
            fuente.setColor(color.getIndex());
            return fuente;
        }

        private static void rellenar(CellStyle estilo, IndexedColors color) {
            estilo.setFillForegroundColor(color.getIndex());
            estilo.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        }

        private static void bordes(CellStyle estilo) {
            estilo.setBorderTop(BorderStyle.THIN);
            estilo.setBorderBottom(BorderStyle.THIN);
            estilo.setBorderLeft(BorderStyle.THIN);
            estilo.setBorderRight(BorderStyle.THIN);
        }
    }
}
