package com.aisa.almacenapi.reporte;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

@Component
public class PdfReporteExporter implements ReporteExporter {

    private static final Color AZUL = new Color(30, 64, 175);
    private static final Color GRIS_ENCABEZADO = new Color(226, 232, 240);
    private static final Color GRIS_CLARO = new Color(241, 245, 249);
    private static final Color GRIS_TEXTO = new Color(100, 116, 139);
    private static final Color ROJO_CLARO = new Color(254, 226, 226);
    private static final Color AMBAR_CLARO = new Color(254, 243, 199);
    private static final Color BORDE = new Color(203, 213, 225);
    private static final DateTimeFormatter GENERADO =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @Override
    public FormatoReporte formato() {
        return FormatoReporte.PDF;
    }

    @Override
    public byte[] exportar(Reporte reporte) {
        // Las tablas anchas (como el kardex) usan una letra más pequeña para caber en la hoja.
        float tamano = reporte.columnas().size() > 10 ? 6.5f : 8f;
        Rectangle hoja = reporte.horizontal() ? PageSize.A4.rotate() : PageSize.A4;
        Document documento = new Document(hoja, 28, 28, 28, 36);
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try {
            PdfWriter writer = PdfWriter.getInstance(documento, salida);
            writer.setPageEvent(new PiePagina());
            documento.addTitle(reporte.titulo());
            documento.open();

            documento.add(new Paragraph(reporte.titulo(), new Font(Font.HELVETICA, 14, Font.BOLD, AZUL)));
            documento.add(cabecera(reporte.cabecera()));
            documento.add(tabla(reporte, tamano));

            Font fuenteNota = new Font(Font.HELVETICA, 7.5f, Font.ITALIC, GRIS_TEXTO);
            for (String nota : reporte.notas()) {
                documento.add(new Paragraph(nota, fuenteNota));
            }
            documento.close();
        } catch (DocumentException e) {
            throw new IllegalStateException("No se pudo generar el PDF", e);
        }
        return salida.toByteArray();
    }

    private PdfPTable cabecera(List<Reporte.Dato> datos) {
        PdfPTable tabla = new PdfPTable(new float[]{1.3f, 3f, 1.3f, 3f});
        tabla.setWidthPercentage(100);
        tabla.setSpacingBefore(6);
        tabla.setSpacingAfter(8);
        Font etiqueta = new Font(Font.HELVETICA, 7.5f, Font.BOLD, GRIS_TEXTO);
        Font valor = new Font(Font.HELVETICA, 8.5f, Font.NORMAL, Color.BLACK);
        for (Reporte.Dato dato : datos) {
            tabla.addCell(celdaSinBorde(new Phrase(dato.etiqueta().toUpperCase(), etiqueta)));
            tabla.addCell(celdaSinBorde(new Phrase(dato.valor(), valor)));
        }
        if (datos.size() % 2 != 0) {
            tabla.addCell(celdaSinBorde(new Phrase("")));
            tabla.addCell(celdaSinBorde(new Phrase("")));
        }
        return tabla;
    }

    private PdfPTable tabla(Reporte reporte, float tamano) {
        List<Reporte.Columna> columnas = reporte.columnas();
        float[] anchos = new float[columnas.size()];
        for (int i = 0; i < anchos.length; i++) {
            anchos[i] = columnas.get(i).ancho();
        }
        PdfPTable tabla = new PdfPTable(anchos);
        tabla.setWidthPercentage(100);
        tabla.setSpacingAfter(6);

        Font fuenteEncabezado = new Font(Font.HELVETICA, tamano, Font.BOLD, Color.BLACK);
        int filasEncabezado = 1;
        if (!reporte.grupos().isEmpty()) {
            filasEncabezado = 2;
            for (Reporte.Grupo grupo : reporte.grupos()) {
                PdfPCell celda = celdaEncabezado(grupo.titulo(), fuenteEncabezado);
                celda.setColspan(grupo.columnas());
                tabla.addCell(celda);
            }
        }
        for (Reporte.Columna columna : columnas) {
            tabla.addCell(celdaEncabezado(columna.titulo(), fuenteEncabezado));
        }
        tabla.setHeaderRows(filasEncabezado);

        for (Reporte.Fila fila : reporte.filas()) {
            Font fuente = fuenteFila(fila.estilo(), tamano);
            Color fondo = fondoFila(fila.estilo());
            for (int i = 0; i < columnas.size(); i++) {
                Reporte.Columna columna = columnas.get(i);
                Object valor = i < fila.celdas().size() ? fila.celdas().get(i) : null;
                PdfPCell celda = new PdfPCell(new Phrase(FormatoCelda.texto(valor, columna.tipo()), fuente));
                celda.setPadding(3);
                celda.setBorderColor(BORDE);
                celda.setHorizontalAlignment(columna.tipo() == Reporte.TipoDato.TEXTO
                        || columna.tipo() == Reporte.TipoDato.FECHA
                        ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT);
                if (fondo != null) {
                    celda.setBackgroundColor(fondo);
                }
                tabla.addCell(celda);
            }
        }
        return tabla;
    }

    private PdfPCell celdaEncabezado(String texto, Font fuente) {
        PdfPCell celda = new PdfPCell(new Phrase(texto, fuente));
        celda.setBackgroundColor(GRIS_ENCABEZADO);
        celda.setBorderColor(BORDE);
        celda.setHorizontalAlignment(Element.ALIGN_CENTER);
        celda.setVerticalAlignment(Element.ALIGN_MIDDLE);
        celda.setPadding(3);
        return celda;
    }

    private PdfPCell celdaSinBorde(Phrase frase) {
        PdfPCell celda = new PdfPCell(frase);
        celda.setBorder(Rectangle.NO_BORDER);
        celda.setPadding(2);
        return celda;
    }

    private Font fuenteFila(Reporte.EstiloFila estilo, float tamano) {
        return switch (estilo) {
            case SUBTOTAL, TOTAL -> new Font(Font.HELVETICA, tamano, Font.BOLD, Color.BLACK);
            case ANULADA -> new Font(Font.HELVETICA, tamano, Font.ITALIC, GRIS_TEXTO);
            case DESTACADA -> new Font(Font.HELVETICA, tamano, Font.ITALIC, Color.BLACK);
            default -> new Font(Font.HELVETICA, tamano, Font.NORMAL, Color.BLACK);
        };
    }

    private Color fondoFila(Reporte.EstiloFila estilo) {
        return switch (estilo) {
            case ALERTA -> ROJO_CLARO;
            case REVERSION -> AMBAR_CLARO;
            case DESTACADA, SUBTOTAL -> GRIS_CLARO;
            case TOTAL -> GRIS_ENCABEZADO;
            default -> null;
        };
    }

    /** Escribe la fecha de generación y el número de página al pie de cada hoja. */
    private static final class PiePagina extends PdfPageEventHelper {

        private final String generado = "Generado el " + LocalDateTime.now().format(GENERADO);
        private final Font fuente = new Font(Font.HELVETICA, 7, Font.NORMAL, GRIS_TEXTO);

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            float y = document.bottom() - 18;
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_LEFT,
                    new Phrase(generado, fuente), document.left(), y, 0);
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_RIGHT,
                    new Phrase("Página " + writer.getPageNumber(), fuente), document.right(), y, 0);
        }
    }
}
