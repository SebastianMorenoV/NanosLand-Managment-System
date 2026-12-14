package com.example.negocio.venta.usecase;

import com.example.negocio.cotizacion.usecase.NombreArchivoPdf;
import com.example.negocio.exception.CotizacionException;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.mycompany.common.dtos.CorteCajaDTO;
import com.mycompany.common.dtos.ReporteLogisticaSemanalDTO;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** El corte de caja en PDF, para imprimirlo y firmarlo al entregar la caja. */
@Service
@RequiredArgsConstructor
public class GenerarCorteCajaPdfUseCase {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy",
        new Locale("es", "MX"));
    private static final Color VERDE = new Color(30, 132, 73);
    private static final Color ROJO = new Color(192, 57, 43);
    private static final Color GRIS = new Color(127, 140, 141);
    private static final Color LINEA = new Color(210, 215, 218);

    private final CorteCajaUseCase corteCajaUseCase;

    /** "Corte de caja 2026-12-13.pdf". */
    public String nombreArchivo(CorteCajaDTO corte) {
        return NombreArchivoPdf.de("Corte de caja " + corte.getFecha());
    }

    public byte[] generar(Long corteId) {
        return generar(corteCajaUseCase.detalle(corteId));
    }

    public byte[] generar(CorteCajaDTO corte) {
        if (corte.isAbierta()) {
            throw new CotizacionException("La caja sigue abierta: primero haz el corte.");
        }
        Font titulo = new Font(Font.HELVETICA, 18, Font.BOLD);
        Font subtitulo = new Font(Font.HELVETICA, 11, Font.BOLD);
        Font normal = new Font(Font.HELVETICA, 10.5f);
        Font negrita = new Font(Font.HELVETICA, 10.5f, Font.BOLD);
        Font chica = new Font(Font.HELVETICA, 9, Font.NORMAL, GRIS);

        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document documento = new Document(PageSize.LETTER, 54, 54, 48, 48);
        try {
            PdfWriter.getInstance(documento, salida);
            documento.open();

            Paragraph encabezado = new Paragraph("CORTE DE CAJA", titulo);
            encabezado.setAlignment(Element.ALIGN_CENTER);
            documento.add(encabezado);
            Paragraph negocio = new Paragraph("Salón de fiestas infantiles Nanos Land · Ventas de productos", chica);
            negocio.setAlignment(Element.ALIGN_CENTER);
            documento.add(negocio);
            Paragraph dia = new Paragraph(capitalizar(corte.getFecha().format(DIA)), subtitulo);
            dia.setAlignment(Element.ALIGN_CENTER);
            dia.setSpacingBefore(6);
            documento.add(dia);

            PdfPTable quien = tabla(2, 1, 1);
            quien.setSpacingBefore(14);
            par(quien, "Abrió: " + hora(corte.getApertura()) + " · " + nulo(corte.getUsuarioApertura()), normal);
            par(quien, "Corte: " + hora(corte.getCierre()) + " · " + nulo(corte.getUsuarioCierre()), normal);
            documento.add(quien);

            documento.add(seccion("EFECTIVO EN CAJA", subtitulo));
            PdfPTable efectivo = tabla(2, 3, 1);
            renglon(efectivo, "Fondo inicial", dinero(corte.getFondoInicial()), normal, normal);
            renglon(efectivo, "+ Ventas en efectivo", dinero(corte.getVentasEfectivo()), normal, normal);
            renglon(efectivo, "= Efectivo que debe haber", dinero(corte.getEfectivoEsperado()), negrita, negrita);
            renglon(efectivo, "Efectivo contado", dinero(corte.getEfectivoContado()), negrita, negrita);
            Font fuenteDiferencia = new Font(Font.HELVETICA, 12, Font.BOLD,
                "Faltante".equals(corte.getResultado()) ? ROJO : VERDE);
            renglon(efectivo, "Diferencia (" + corte.getResultado().toLowerCase() + ")",
                dineroConSigno(corte.getDiferencia()), fuenteDiferencia, fuenteDiferencia);
            documento.add(efectivo);

            documento.add(seccion("VENTAS DEL DÍA", subtitulo));
            PdfPTable ventas = tabla(2, 3, 1);
            renglon(ventas, "Efectivo", dinero(corte.getVentasEfectivo()), normal, normal);
            renglon(ventas, "Tarjeta (no está en la caja)", dinero(corte.getVentasTarjeta()), normal, normal);
            renglon(ventas, "Transferencia (no está en la caja)", dinero(corte.getVentasTransferencia()), normal, normal);
            renglon(ventas, "Total vendido", dinero(corte.getTotalVendido()), negrita, negrita);
            renglon(ventas, "Ventas registradas", String.valueOf(corte.getNumeroVentas()), normal, normal);
            renglon(ventas, "Ventas canceladas", String.valueOf(corte.getVentasCanceladas()), normal, normal);
            documento.add(ventas);

            documento.add(seccion("PRODUCTOS VENDIDOS", subtitulo));
            if (corte.getProductos().isEmpty()) {
                documento.add(new Paragraph("No se vendió ningún producto.", normal));
            } else {
                PdfPTable productos = tabla(3, 4, 1, 1.4f);
                for (String columna : new String[]{"PRODUCTO", "PIEZAS", "IMPORTE"}) {
                    PdfPCell celda = celda(columna, chica, columna.equals("PRODUCTO") ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT);
                    celda.setBorder(Rectangle.BOTTOM);
                    celda.setBorderColor(GRIS);
                    productos.addCell(celda);
                }
                for (CorteCajaDTO.ProductoVendido vendido : corte.getProductos()) {
                    productos.addCell(conLinea(celda(vendido.getNombre(), normal, Element.ALIGN_LEFT)));
                    productos.addCell(conLinea(celda(String.valueOf(vendido.getPiezas()), normal, Element.ALIGN_RIGHT)));
                    productos.addCell(conLinea(celda(dinero(vendido.getImporte()), normal, Element.ALIGN_RIGHT)));
                }
                documento.add(productos);
            }

            if (corte.getNota() != null) {
                Paragraph nota = new Paragraph();
                nota.setSpacingBefore(12);
                nota.add(new Phrase("Nota: ", negrita));
                nota.add(new Phrase(corte.getNota(), normal));
                documento.add(nota);
            }

            PdfPTable firmas = tabla(2, 1, 1);
            firmas.setSpacingBefore(60);
            for (String quienFirma : new String[]{"Entregó", "Recibió"}) {
                PdfPCell celda = celda("______________________________\n" + quienFirma, normal, Element.ALIGN_CENTER);
                firmas.addCell(celda);
            }
            documento.add(firmas);

            documento.close();
            return salida.toByteArray();
        } catch (Exception e) {
            try { documento.close(); } catch (Exception ignorada) { }
            throw new CotizacionException("No se pudo generar el corte: " + e.getMessage());
        }
    }

    private static Paragraph seccion(String texto, Font fuente) {
        Paragraph seccion = new Paragraph(texto, fuente);
        seccion.setSpacingBefore(16);
        seccion.setSpacingAfter(4);
        return seccion;
    }

    private static PdfPTable tabla(int columnas, float... anchos) throws Exception {
        PdfPTable tabla = new PdfPTable(columnas);
        tabla.setWidthPercentage(100);
        tabla.setWidths(anchos);
        return tabla;
    }

    private static PdfPCell celda(String texto, Font fuente, int alineacion) {
        PdfPCell celda = new PdfPCell(new Phrase(texto, fuente));
        celda.setBorder(Rectangle.NO_BORDER);
        celda.setHorizontalAlignment(alineacion);
        celda.setPaddingTop(3);
        celda.setPaddingBottom(5);
        return celda;
    }

    private static PdfPCell conLinea(PdfPCell celda) {
        celda.setBorder(Rectangle.BOTTOM);
        celda.setBorderColor(LINEA);
        return celda;
    }

    private static void par(PdfPTable tabla, String texto, Font fuente) {
        tabla.addCell(celda(texto, fuente, Element.ALIGN_LEFT));
    }

    private static void renglon(PdfPTable tabla, String concepto, String monto, Font fuenteConcepto, Font fuenteMonto) {
        tabla.addCell(conLinea(celda(concepto, fuenteConcepto, Element.ALIGN_LEFT)));
        tabla.addCell(conLinea(celda(monto, fuenteMonto, Element.ALIGN_RIGHT)));
    }

    private static String hora(java.time.LocalDateTime fechaHora) {
        return fechaHora == null ? "—" : ReporteLogisticaSemanalDTO.horaTexto(fechaHora.toLocalTime());
    }

    private static String nulo(String texto) {
        return texto == null ? "—" : texto;
    }

    static String dinero(Double monto) {
        return monto == null ? "—" : String.format("$%,.2f", monto);
    }

    /** "+$20.00", "-$15.50" o "$0.00". */
    static String dineroConSigno(Double monto) {
        if (monto == null) return "—";
        if (Math.abs(monto) < 0.005) return "$0.00";
        return (monto > 0 ? "+" : "-") + String.format("$%,.2f", Math.abs(monto));
    }

    private static String capitalizar(String texto) {
        return texto.isEmpty() ? texto : Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }
}
