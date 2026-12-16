package com.aisa.almacenapi.reporte;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

/**
 * HU-12 · Los exportadores reciben un {@link Reporte} y generan un archivo válido, no vacío,
 * con las columnas y los totales que armó el servicio.
 */
class ReporteExportadoresTest {

    private final PdfReporteExporter pdf = new PdfReporteExporter();
    private final ExcelReporteExporter excel = new ExcelReporteExporter();

    @Test
    void pdfNoEstaVacioYTieneTituloColumnasYTotal() throws Exception {
        byte[] archivo = pdf.exportar(reporteSimple());

        assertThat(archivo).isNotEmpty();
        assertThat(new String(archivo, 0, 4, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");

        String texto = textoPdf(archivo);
        assertThat(texto).contains("Reporte de prueba");
        assertThat(texto).contains("Código");
        assertThat(texto).contains("Cantidad");
        assertThat(texto).contains("Total");
        assertThat(texto).contains("Total general");
        assertThat(texto).contains("1,650.00");
        assertThat(texto).contains("01/12/2026");
    }

    @Test
    void pdfConGruposDibujaElEncabezadoAgrupadoYLaNota() throws Exception {
        byte[] archivo = pdf.exportar(reporteKardex());

        String texto = textoPdf(archivo);
        assertThat(texto).contains("Kardex de prueba");
        assertThat(texto).contains("Documento");
        assertThat(texto).contains("Operación");
        assertThat(texto).contains("Entradas");
        assertThat(texto).contains("Salidas");
        assertThat(texto).contains("Saldo final");
        assertThat(texto).contains("Totales del");
        assertThat(texto).contains("periodo");
        assertThat(texto).contains("Nota de reversión");
    }

    @Test
    void excelNoEstaVacioYTieneColumnasValoresNumericosYTotal() throws Exception {
        byte[] archivo = excel.exportar(reporteSimple());

        assertThat(archivo).isNotEmpty();
        try (Workbook libro = WorkbookFactory.create(new ByteArrayInputStream(archivo))) {
            Sheet hoja = libro.getSheetAt(0);
            assertThat(hoja.getSheetName()).isEqualTo("Reporte de prueba");

            int filaEncabezado = filaConTexto(hoja, "Código");
            assertThat(filaEncabezado).isGreaterThanOrEqualTo(0);
            assertThat(texto(hoja, filaEncabezado, 0)).isEqualTo("Código");
            assertThat(texto(hoja, filaEncabezado, 1)).isEqualTo("Cantidad");
            assertThat(texto(hoja, filaEncabezado, 2)).isEqualTo("Costo unitario");
            assertThat(texto(hoja, filaEncabezado, 3)).isEqualTo("Total");
            assertThat(texto(hoja, filaEncabezado, 4)).isEqualTo("Fecha");

            Row primeraFila = hoja.getRow(filaEncabezado + 1);
            assertThat(primeraFila.getCell(0).getStringCellValue()).isEqualTo("PLA-001");
            assertThat(primeraFila.getCell(1).getCellType()).isEqualTo(CellType.NUMERIC);
            assertThat(primeraFila.getCell(1).getNumericCellValue()).isEqualTo(10.0);
            assertThat(primeraFila.getCell(2).getNumericCellValue()).isEqualTo(110.0);
            assertThat(primeraFila.getCell(3).getNumericCellValue()).isEqualTo(1100.0);
            assertThat(DateUtil.isCellDateFormatted(primeraFila.getCell(4))).isTrue();

            Row total = hoja.getRow(filaEncabezado + 3);
            assertThat(total.getCell(0).getStringCellValue()).isEqualTo("Total general");
            assertThat(total.getCell(3).getCellType()).isEqualTo(CellType.NUMERIC);
            assertThat(total.getCell(3).getNumericCellValue()).isEqualTo(1650.0);
            assertThat(((org.apache.poi.xssf.usermodel.XSSFCellStyle) total.getCell(3).getCellStyle())
                    .getFont().getBold()).isTrue();

            assertThat(filaConTexto(hoja, "Nota de prueba")).isGreaterThanOrEqualTo(0);
        }
    }

    @Test
    void excelConGruposMezclaEncabezadosYConservaElTotal() throws Exception {
        byte[] archivo = excel.exportar(reporteKardex());

        try (Workbook libro = WorkbookFactory.create(new ByteArrayInputStream(archivo))) {
            Sheet hoja = libro.getSheetAt(0);
            assertThat(hoja.getNumMergedRegions()).isGreaterThanOrEqualTo(2);

            int filaGrupos = filaConTexto(hoja, "Documento");
            int filaEncabezado = filaConTexto(hoja, "Fecha");
            assertThat(filaGrupos).isGreaterThanOrEqualTo(0);
            assertThat(filaEncabezado).isGreaterThan(filaGrupos);
            assertThat(texto(hoja, filaGrupos, 4)).isEqualTo("Operación");
            assertThat(texto(hoja, filaGrupos, 6)).isEqualTo("Entradas");
            assertThat(texto(hoja, filaGrupos, 9)).isEqualTo("Salidas");
            assertThat(texto(hoja, filaGrupos, 12)).isEqualTo("Saldo final");

            Row total = hoja.getRow(filaEncabezado + 3);
            assertThat(total.getCell(5).getStringCellValue()).isEqualTo("Totales del periodo");
            assertThat(total.getCell(6).getNumericCellValue()).isEqualTo(15.0);
            assertThat(total.getCell(8).getNumericCellValue()).isEqualTo(1750.0);
            assertThat(total.getCell(14).getNumericCellValue()).isEqualTo(2200.0);
        }
    }

    private static String textoPdf(byte[] archivo) throws Exception {
        PdfReader reader = new PdfReader(archivo);
        try {
            return new PdfTextExtractor(reader).getTextFromPage(1);
        } finally {
            reader.close();
        }
    }

    private static int filaConTexto(Sheet hoja, String buscado) {
        for (Row fila : hoja) {
            for (Cell celda : fila) {
                if (celda.getCellType() == CellType.STRING && buscado.equals(celda.getStringCellValue())) {
                    return fila.getRowNum();
                }
            }
        }
        return -1;
    }

    private static String texto(Sheet hoja, int fila, int columna) {
        return hoja.getRow(fila).getCell(columna).getStringCellValue();
    }

    private static Reporte reporteSimple() {
        return new Reporte(
                "Reporte de prueba",
                "reporte_prueba",
                List.of(new Reporte.Dato("Empresa", "ATLANTIC INTERNATIONAL SUD AMERICA E.I.R.L."),
                        new Reporte.Dato("Periodo", "01/12/2026 al 31/12/2026")),
                List.of(),
                List.of(new Reporte.Columna("Código", Reporte.TipoDato.TEXTO, 1.5f),
                        new Reporte.Columna("Cantidad", Reporte.TipoDato.CANTIDAD, 1f),
                        new Reporte.Columna("Costo unitario", Reporte.TipoDato.COSTO, 1.2f),
                        new Reporte.Columna("Total", Reporte.TipoDato.MONEDA, 1.2f),
                        new Reporte.Columna("Fecha", Reporte.TipoDato.FECHA, 1f)),
                List.of(new Reporte.Fila(List.of("PLA-001", new BigDecimal("10.000"),
                                new BigDecimal("110.0000"), new BigDecimal("1100.00"),
                                LocalDate.of(2026, 12, 1)), Reporte.EstiloFila.NORMAL),
                        new Reporte.Fila(List.of("PLA-002", new BigDecimal("5.000"),
                                new BigDecimal("110.0000"), new BigDecimal("550.00"),
                                LocalDate.of(2026, 12, 2)), Reporte.EstiloFila.NORMAL),
                        new Reporte.Fila(Arrays.asList("Total general", null, null,
                                new BigDecimal("1650.00"), null), Reporte.EstiloFila.TOTAL)),
                List.of("Nota de prueba"),
                false);
    }

    private static Reporte reporteKardex() {
        return new Reporte(
                "Kardex de prueba",
                "kardex_prueba",
                List.of(new Reporte.Dato("Empresa", "ATLANTIC INTERNATIONAL SUD AMERICA E.I.R.L."),
                        new Reporte.Dato("Periodo", "01/12/2026 al 31/12/2026")),
                List.of(new Reporte.Grupo("Documento", 4),
                        new Reporte.Grupo("Operación", 2),
                        new Reporte.Grupo("Entradas", 3),
                        new Reporte.Grupo("Salidas", 3),
                        new Reporte.Grupo("Saldo final", 3)),
                List.of(new Reporte.Columna("Fecha", Reporte.TipoDato.FECHA, 1.2f),
                        new Reporte.Columna("Tipo doc.", Reporte.TipoDato.TEXTO, 0.8f),
                        new Reporte.Columna("Serie", Reporte.TipoDato.TEXTO, 0.8f),
                        new Reporte.Columna("Número", Reporte.TipoDato.TEXTO, 1.2f),
                        new Reporte.Columna("Tipo op.", Reporte.TipoDato.TEXTO, 1f),
                        new Reporte.Columna("Detalle", Reporte.TipoDato.TEXTO, 2f),
                        new Reporte.Columna("Cantidad", Reporte.TipoDato.CANTIDAD, 1f),
                        new Reporte.Columna("Costo unitario", Reporte.TipoDato.COSTO, 1.2f),
                        new Reporte.Columna("Costo total", Reporte.TipoDato.MONEDA, 1.2f),
                        new Reporte.Columna("Cantidad", Reporte.TipoDato.CANTIDAD, 1f),
                        new Reporte.Columna("Costo unitario", Reporte.TipoDato.COSTO, 1.2f),
                        new Reporte.Columna("Costo total", Reporte.TipoDato.MONEDA, 1.2f),
                        new Reporte.Columna("Cantidad", Reporte.TipoDato.CANTIDAD, 1f),
                        new Reporte.Columna("Costo unitario", Reporte.TipoDato.COSTO, 1.2f),
                        new Reporte.Columna("Costo total", Reporte.TipoDato.MONEDA, 1.2f)),
                List.of(new Reporte.Fila(Arrays.asList(LocalDate.of(2026, 12, 2), "00", "SI", "00000001",
                                "16", "Saldo inicial", new BigDecimal("10.000"), new BigDecimal("100.0000"),
                                new BigDecimal("1000.00"), null, null, null, new BigDecimal("10.000"),
                                new BigDecimal("100.0000"), new BigDecimal("1000.00")),
                                Reporte.EstiloFila.DESTACADA),
                        new Reporte.Fila(Arrays.asList(LocalDate.of(2026, 12, 3), "00", "NS", "00000002",
                                "99", "Reversión", new BigDecimal("5.000"), new BigDecimal("110.0000"),
                                new BigDecimal("550.00"), null, null, null, new BigDecimal("15.000"),
                                new BigDecimal("110.0000"), new BigDecimal("1650.00")),
                                Reporte.EstiloFila.REVERSION),
                        new Reporte.Fila(Arrays.asList(null, null, null, null, null, "Totales del periodo",
                                new BigDecimal("15.000"), null, new BigDecimal("1750.00"),
                                new BigDecimal("0.000"), null, new BigDecimal("0.00"),
                                new BigDecimal("15.000"), new BigDecimal("110.0000"),
                                new BigDecimal("2200.00")), Reporte.EstiloFila.TOTAL)),
                List.of("Nota de reversión"),
                true);
    }
}
