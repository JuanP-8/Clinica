package pdf;

import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Document;
import com.itextpdf.text.DocumentException;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfWriter;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import modelo.ResultadoTabla;

public class ReportePDF {

    //configura la region de mexico, para que el dinero muestre coma en miles y punto para decimales
    private static final Locale MEXICO = Locale.of("es", "MX");
    //fecha y hora exacta q se creo pdf
    private static final DateTimeFormatter FORMATO_GENERACION = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final BaseColor COLOR_PRIMARIO = new BaseColor(15, 23, 42);//azul marino
    private static final BaseColor COLOR_TEXTO = new BaseColor(51, 65, 85);//gris
    private static final BaseColor COLOR_FILA_ALTERNA = new BaseColor(241, 245, 249);//gris claro
    private static final BaseColor COLOR_PIE = new BaseColor(100, 116, 139);//gris medio

    private static final Font FUENTE_TITULO = new Font(Font.FontFamily.HELVETICA, 18, Font.BOLD, COLOR_PRIMARIO);
    private static final Font FUENTE_ENCABEZADO = new Font(Font.FontFamily.HELVETICA, 9, Font.BOLD, BaseColor.WHITE);
    private static final Font FUENTE_NORMAL = new Font(Font.FontFamily.HELVETICA, 9, Font.NORMAL, COLOR_TEXTO);
    private static final Font FUENTE_PIE = new Font(Font.FontFamily.HELVETICA, 8, Font.ITALIC, COLOR_PIE);

    //recibe ruta donde se guardara, titulo,tabla con datos, y resumen
    public static void generar(String ruta, String titulo, ResultadoTabla resultado, String resumen)
            throws DocumentException, IOException {
        if (resultado == null) {
            throw new IllegalArgumentException("No hay datos para generar el reporte.");
        }
        //horizontal,                                              //margenes , izq,der,arriba,abajo
        Document documento = new Document(PageSize.LETTER.rotate(), 30, 30, 35, 35);
        try (FileOutputStream salida = new FileOutputStream(ruta)) {
            PdfWriter.getInstance(documento, salida);
            documento.open();
            try {
                agregarEncabezado(documento, titulo);
                //para remplazar null, por vacios , para no mostrar null en pdfs
                String[] columnas = resultado.columnas() != null ? resultado.columnas() : new String[0];
                List<Object[]> filas = resultado.filas() != null ? resultado.filas() : List.of();
                if (columnas.length > 0) {
                    documento.add(crearTabla(columnas, filas));
                }

                agregarPie(documento, resumen);
            } finally {
                if (documento.isOpen()) {
                    documento.close();
                }
            }
        }
    }

    private static void agregarEncabezado(Document documento, String titulo) throws DocumentException {
        Paragraph encabezado = new Paragraph(titulo != null ? titulo : "Reporte", FUENTE_TITULO);
        encabezado.setAlignment(Element.ALIGN_CENTER);
        encabezado.setSpacingAfter(8);
        documento.add(encabezado);

        Paragraph fecha = new Paragraph(
                "Fecha de generación: " + LocalDateTime.now().format(FORMATO_GENERACION),
                FUENTE_NORMAL);
        fecha.setAlignment(Element.ALIGN_RIGHT);
        fecha.setSpacingAfter(12);
        documento.add(fecha);
    }

    private static PdfPTable crearTabla(String[] columnas, List<Object[]> filas) throws DocumentException {
        PdfPTable tabla = new PdfPTable(columnas.length);//tabla con columnas exactas
        tabla.setWidthPercentage(100);//ocupar ancho util , de margen a margen
        tabla.setHeaderRows(1);//primer fila encabezados , en caso de varias pags ,se repiten encabezados
        tabla.setSpacingAfter(12);
        tabla.setWidths(calcularAnchos(columnas, filas));

        //encabezados
        for (String columna : columnas) {
            //recorre cada titulo de columna , y le da formato
            PdfPCell celda = new PdfPCell(new Phrase(columna != null ? columna : "", FUENTE_ENCABEZADO));
            celda.setBackgroundColor(COLOR_PRIMARIO);
            celda.setHorizontalAlignment(Element.ALIGN_CENTER);
            celda.setVerticalAlignment(Element.ALIGN_MIDDLE);
            celda.setPadding(7);
            tabla.addCell(celda);
        }
        //datos de tablas
        //filas
        for (int i = 0; i < filas.size(); i++) {
            Object[] fila = filas.get(i);
            //celdas
            for (int c = 0; c < columnas.length; c++) {
                Object valor = fila != null && c < fila.length ? fila[c] : null;
                PdfPCell celda = new PdfPCell(new Phrase(formatear(valor), FUENTE_NORMAL));
                celda.setPadding(6);
                celda.setVerticalAlignment(Element.ALIGN_MIDDLE);
                //efecto cebra , para pintar fondo blancas y grises
                if (i % 2 == 1) {
                    celda.setBackgroundColor(COLOR_FILA_ALTERNA);
                }
                //si llega dinero , alinear a la derecha
                if (valor instanceof BigDecimal || valor instanceof Number) {
                    celda.setHorizontalAlignment(Element.ALIGN_RIGHT);
                }
                tabla.addCell(celda);
            }
        }

        return tabla;
    }

    private static float[] calcularAnchos(String[] columnas, List<Object[]> filas) {
        float[] anchos = new float[columnas.length];
        //recorrer columnas
        for (int i = 0; i < columnas.length; i++) {
            int largo = columnas[i] != null ? columnas[i].length() : 0;//busca el dato mas largo en esa columna
            for (Object[] fila : filas) {
                if (fila != null && i < fila.length) {
                    largo = Math.max(largo, formatear(fila[i]).length());
                }
            }
            anchos[i] = Math.min(largo, 24) + 6; //maximo de 24 caracteres, si llega mas, salto de linea
        }
        return anchos;
    }

    private static void agregarPie(Document documento, String resumen) throws DocumentException {
        Paragraph pie = new Paragraph(resumen != null ? resumen : "", FUENTE_NORMAL);
        pie.setSpacingBefore(5);
        documento.add(pie);
        //resumen total registros, y/o subtotal
        Paragraph sistema = new Paragraph("Sistema Clínico - Consultas y Reportes", FUENTE_PIE);
        sistema.setSpacingBefore(12);
        sistema.setAlignment(Element.ALIGN_CENTER);
        documento.add(sistema);
    }

    private static String formatear(Object valor) {
        // si es null , agrega""
        if (valor == null) {
            return "";
        }
        //si es dinero aplica formato pesos = $ %=donde se pone el num, .2f dos decimales
        if (valor instanceof BigDecimal) {
            return String.format(MEXICO, "$%,.2f", valor);
        }
        return valor.toString();
    }
}
