package com.example.negocio.cotizacion.usecase;

import com.example.negocio.exception.CotizacionException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.lowagie.text.Chunk;
import com.lowagie.text.ListItem;
import com.lowagie.text.List;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.dominio.Pago;
import com.mycompany.persistencia.repository.CotizacionRepository;
import com.mycompany.persistencia.repository.PagoRepository;

import java.io.ByteArrayOutputStream;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class GenerarContratoUseCase {

    private final CotizacionRepository cotizacionRepository;
    private final PagoRepository pagoRepository;

    /**
     * Nombre sugerido para guardar el contrato, p. ej. "Contrato COT-2026-0012 - Juan Pérez.pdf".
     * El folio de la cotización es único, así que no se confunde con el contrato de otra.
     */
    @Transactional(readOnly = true)
    public String nombreArchivo(Long cotizacionId) {
        Cotizacion cotizacion = cotizacionId == null ? null : cotizacionRepository.findById(cotizacionId).orElse(null);
        if (cotizacion == null) {
            return NombreArchivoPdf.de("Contrato");
        }
        return NombreArchivoPdf.de("Contrato " + cotizacion.getFolio(),
                cotizacion.getCliente() != null ? cotizacion.getCliente().getNombre() : null);
    }

    /**
     * Factores de tamaño a probar, del más grande al más chico: el contrato sale con el más
     * grande con el que cabe en una hoja, así uno corto llena la hoja y uno cargado no se pasa.
     * Los menores a 1 son solo para los muy cargados (muchos extras con especificaciones).
     */
    static final float[] ESCALAS = {1.35f, 1.30f, 1.25f, 1.20f, 1.15f, 1.10f, 1.05f, 1.0f, 0.95f, 0.90f};

    @Transactional(readOnly = true)
    public byte[] generarContrato(Long cotizacionId) {
        if (cotizacionId == null) {
            throw new CotizacionException("Debe indicar la cotización.");
        }

        Cotizacion cotizacion = cotizacionRepository.findById(cotizacionId)
                .orElseThrow(() -> new CotizacionException("No existe la cotización indicada."));

        java.util.List<Pago> pagos = pagoRepository.findByCotizacionId(cotizacionId);
        double anticipo = pagos == null ? 0.0 : pagos.stream().mapToDouble(Pago::getCantidad).sum();

        java.awt.image.BufferedImage logo = logoReducido();
        for (float factor : ESCALAS) {
            byte[] pdf = escribir(cotizacion, anticipo, new Escala(factor), logo);
            if (paginas(pdf) <= 1) return pdf;
        }
        // Ni con la letra más chica cabe en una hoja: mejor dos hojas con letra normal que una
        // primera hoja con letra diminuta.
        return escribir(cotizacion, anticipo, new Escala(1.0f), logo);
    }

    /** Medidas del contrato multiplicadas por un factor (1 = lo más compacto). */
    record Escala(float factor) {
        float de(float medida) {
            return medida * factor;
        }

        Font letra(float tamano, int estilo) {
            return new Font(Font.HELVETICA, tamano * factor, estilo);
        }
    }

    static int paginas(byte[] pdf) {
        try {
            com.lowagie.text.pdf.PdfReader lector = new com.lowagie.text.pdf.PdfReader(pdf);
            int paginas = lector.getNumberOfPages();
            lector.close();
            return paginas;
        } catch (java.io.IOException e) {
            return 1;
        }
    }

    private byte[] escribir(Cotizacion cotizacion, double anticipo, Escala e, java.awt.image.BufferedImage logo) {
        String folio = cotizacion.getFolio();
        var cliente = cotizacion.getCliente();
        var paquete = cotizacion.getPaquete();
        // El paquete como se vendió (su copia en la cotización), no como esté hoy en el catálogo.
        String descripcionPaquete = paquete == null ? "" : com.mycompany.common.util.DescripcionPaquete.de(
            PaqueteCotizado.nombre(cotizacion),
            cotizacion.getComida() != null ? cotizacion.getComida().getNombre() : null,
            cotizacion.getPersonas());
        var evento = cotizacion.getEvento();

        double total = cotizacion.getTotal();
        double saldo = total - anticipo;
        if (saldo < 0) saldo = 0;

        NumberFormat money = NumberFormat.getCurrencyInstance(new java.util.Locale("es", "MX"));
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("EEEE dd 'de' MMMM 'del' yyyy", new java.util.Locale("es", "MX"));

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        // Tamaño oficio (21.6 × 34 cm), el papel en que se imprime; todo debe caber en una hoja.
        Document document = new Document(OFICIO, MARGEN, MARGEN, 22, 22);

        try {
            PdfWriter writer = PdfWriter.getInstance(document, baos);
            document.open();

            Font titleFont = e.letra(16, Font.BOLD);
            Font subtitleFont = e.letra(10, Font.BOLD);
            Font normalFont = e.letra(9.5f, Font.NORMAL);
            Font boldFont = e.letra(9.5f, Font.BOLD);
            Font smallFont = e.letra(8.5f, Font.NORMAL);
            Font smallBoldFont = e.letra(8.5f, Font.BOLD);

            // HEADER
            PdfPTable headerTable = new PdfPTable(2);
            headerTable.setWidthPercentage(100);
            headerTable.setWidths(new int[]{1, 3});
            
            PdfPCell logoCell = celdaLogo(logo, e.de(72), titleFont);
            logoCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            logoCell.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
            logoCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            headerTable.addCell(logoCell);

            PdfPCell textCell = new PdfPCell();
            textCell.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
            textCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            Paragraph p1 = new Paragraph("CONTRATO DE ARRENDAMIENTO DE EVENTO\n", subtitleFont);
            p1.setAlignment(Element.ALIGN_CENTER);
            Paragraph p2 = new Paragraph("SALÓN DE FIESTAS INFANTILES NANOS LAND\nUBICADO EN CALLE ALLENDE ESQUINA CON TEBARI.\nCD. OBREGON, SONORA", smallFont);
            p2.setAlignment(Element.ALIGN_CENTER);
            textCell.addElement(p1);
            textCell.addElement(p2);
            headerTable.addCell(textCell);
            
            document.add(headerTable);

            // DATE & FOLIO
            Paragraph dateFolio = new Paragraph();
            dateFolio.add(new Chunk("Folio: ", boldFont));
            dateFolio.add(new Chunk(folio != null ? folio : "______", normalFont));
            dateFolio.add(new Chunk("                  A " + LocalDate.now().getDayOfMonth() + " DE " + 
                                     LocalDate.now().getMonth().getDisplayName(java.time.format.TextStyle.FULL, new java.util.Locale("es", "MX")).toUpperCase() + " DEL "+ LocalDate.now().getYear(), normalFont));
            dateFolio.setAlignment(Element.ALIGN_RIGHT);
            document.add(dateFolio);

            // DATOS DEL CLIENTE: en dos renglones, como en el contrato de papel
            document.add(titulo("DATOS DEL CLIENTE", subtitleFont, e));
            String direccion = "";
            if (cliente != null && cliente.getDireccion() != null) {
                String c = cliente.getDireccion().getCalle() != null ? cliente.getDireccion().getCalle() : "";
                String col = cliente.getDireccion().getColonia() != null ? ", Col. " + cliente.getDireccion().getColonia() : "";
                String ciu = cliente.getDireccion().getCiudad() != null ? ", " + cliente.getDireccion().getCiudad() : "";
                String cp = cliente.getDireccion().getCodigoPostal() != null ? " CP " + cliente.getDireccion().getCodigoPostal() : "";
                if (!c.isEmpty() || !col.isEmpty()) {
                    direccion = c + col + ciu + cp;
                }
            }
            PdfPTable tableCliente = tablaDosColumnas(boldFont, e);
            addPar(tableCliente, "NOMBRE:", cliente != null ? cliente.getNombre() : "", boldFont, normalFont, e);
            addPar(tableCliente, "TELÉFONO:", cliente != null && cliente.getTelefono() != null ? cliente.getTelefono() : "", boldFont, normalFont, e);
            addPar(tableCliente, "FESTEJADO (A):", evento != null && festejado(evento) != null ? festejado(evento) : "", boldFont, normalFont, e);
            addPar(tableCliente, "DIRECCIÓN:", direccion, boldFont, normalFont, e);
            document.add(tableCliente);

            // DATOS DEL EVENTO
            document.add(titulo("DATOS DEL EVENTO", subtitleFont, e));
            PdfPTable tableEvento = tablaDosColumnas(boldFont, e);
            String fechaStr = (evento != null && evento.getFecha() != null) ? evento.getFecha().format(fmt).toUpperCase() : "";
            // Fecha y horario cada uno a todo lo ancho: una fecha larga ("MIÉRCOLES 30 DE
            // SEPTIEMBRE DEL 2026") no cabe junto al horario sin partirse.
            addFila(tableEvento, "FECHA:", fechaStr, boldFont, normalFont, e);
            String hrInicio = (evento != null && evento.getHoraInicio() != null) ? hora(evento.getHoraInicio()) : "________";
            String hrSalida = (evento != null && evento.getHoraFin() != null) ? hora(evento.getHoraFin()) : "________";
            addFila(tableEvento, "HORARIO:", hrInicio + " a " + hrSalida, boldFont, normalFont, e);
            addFila(tableEvento, "TIPO DE PAQUETE:", paquete != null ? descripcionPaquete : "", boldFont, normalFont, e);
            var precioPaquete = com.example.negocio.precio.CalcularPrecioPaqueteUseCase.pactado(cotizacion);
            if (paquete != null && precioPaquete.tieneDescuento()) {
                addFila(tableEvento, "DESCUENTO:", precioPaquete.descuento() + ": -" + money.format(precioPaquete.montoDescuento())
                        + " (precio de lista del paquete " + money.format(precioPaquete.precioLista()) + ")",
                        boldFont, normalFont, e);
            }
            String descuentoEspecial = com.example.negocio.precio.DescuentoEspecial.descripcion(cotizacion);
            if (descuentoEspecial != null) {
                addFila(tableEvento, "DESCUENTO ESPECIAL:", descuentoEspecial + ": -"
                        + money.format(cotizacion.getDescuentoEspecialMonto()), boldFont, normalFont, e);
            }
            Phrase pagosEvento = new Phrase();
            pagosEvento.add(new Chunk("COSTO TOTAL: ", boldFont));
            pagosEvento.add(new Chunk(money.format(total) + "        ", normalFont));
            pagosEvento.add(new Chunk("ANTICIPO: ", boldFont));
            pagosEvento.add(new Chunk(money.format(anticipo) + "        ", normalFont));
            pagosEvento.add(new Chunk("SALDO RESTANTE: ", boldFont));
            pagosEvento.add(new Chunk(money.format(saldo), normalFont));
            PdfPCell celdaPagos = new PdfPCell(pagosEvento);
            celdaPagos.setColspan(4);
            celdaPagos.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
            celdaPagos.setPaddingTop(e.de(3));
            tableEvento.addCell(celdaPagos);
            document.add(tableEvento);

            // SU RENTA O PAQUETE INCLUYE
            document.add(titulo("SU RENTA O PAQUETE INCLUYE:", subtitleFont, e));
            String incluye = paquete != null ? PaqueteCotizado.descripcion(cotizacion) : null;
            if (incluye != null) {
                document.add(new Paragraph(e.de(12f), incluye, normalFont));
            }
            if (cotizacion.getComida() != null) {
                document.add(new Paragraph(e.de(12f), "Comida: " + cotizacion.getComida().getNombre()
                    + (cotizacion.getPersonas() != null ? " para " + cotizacion.getPersonas() + " personas" : ""), normalFont));
            }
            if (cotizacion.getMejoras() != null && !cotizacion.getMejoras().isEmpty()) {
                // Servicios del paquete que se cambiaron por otros, con la diferencia que se cobra.
                document.add(new Paragraph(e.de(12f), "Mejoras al paquete:", smallBoldFont));
                for (var mejora : cotizacion.getMejoras()) {
                    document.add(new Paragraph(e.de(12f), "- " + MejorasCotizacion.descripcion(mejora)
                        + " (+" + money.format(mejora.getPrecio()) + ")", normalFont));
                }
            }

            // HORARIO DE SERVICIOS: a qué hora llega cada cosa y lo que se pidió (lo del paquete
            // y los extras). Sin hora, el espacio para escribirla a mano.
            java.util.List<ServicioContrato> delPaquete = serviciosDelPaquete(cotizacion);
            java.util.List<ServicioContrato> extras = serviciosExtra(cotizacion);
            if (!delPaquete.isEmpty() || !extras.isEmpty()) {
                document.add(titulo("HORARIO DE SERVICIOS", subtitleFont, e));
                PdfPTable horario = new PdfPTable(3);
                horario.setWidthPercentage(100);
                horario.setWidths(new float[]{0.9f, 3.1f, 3.6f});
                horario.setHeaderRows(1);
                for (String encabezado : new String[]{"LLEGA", "SERVICIO", "ESPECIFICACIONES"}) {
                    PdfPCell celda = new PdfPCell(new Phrase(encabezado, smallBoldFont));
                    // Sin fondo: solo la línea abajo, para que se imprima limpio.
                    celda.setBorder(com.lowagie.text.Rectangle.BOTTOM);
                    celda.setBorderColor(new java.awt.Color(150, 150, 150));
                    celda.setPadding(e.de(3));
                    horario.addCell(celda);
                }
                agregarServicios(horario, "Incluido en su paquete", delPaquete, smallBoldFont, smallFont, e);
                agregarServicios(horario, "Extras contratados", extras, smallBoldFont, smallFont, e);
                document.add(horario);
            }

            // Las notas que se capturaron, solo si las hay: la hora y lo que se pidió ya van arriba.
            String notas = notasDelContrato(cotizacion);
            if (notas != null) {
                Paragraph nota = new Paragraph();
                nota.setLeading(e.de(12f));
                nota.setSpacingBefore(e.de(4));
                nota.add(new Chunk("Nota: ", boldFont));
                nota.add(new Chunk(notas, normalFont));
                document.add(nota);
            }

            // CLAUSULAS Y CONDICIONES
            document.add(titulo("CLAUSULAS Y CONDICIONES", subtitleFont, e));
            List list = new List(List.UNORDERED, e.de(10));
            list.setListSymbol("\u2022");
            
            String[] clausulas = {
                "Cualquier desperfecto ocasionado al inmueble o mobiliario, será pagado por el contratante.",
                "El anticipo será de $3,000.00, no hay devolución o traspaso por cancelación. Podrá reagendar su fecha dando aviso con al menos 21 días de anticipación, para moverla a un lapso no mayor de 120 días. Si desea una fecha posterior se cobrará un ajuste de $800.00 con precios sujetos a cambios. Si desea reagendar sin cumplir los 21 días tendrá que pagar $3000.00 para poder hacerlo. Se deberá liquidar 7 días antes de la fecha de su evento, en efectivo (o se cobrará IVA). De no realizarse la liquidación se dará por cancelado el evento.",
                "La capacidad máxima es de 120 personas incluyendo niños. Se colocarán máximo 10 mesas con 10 sillas. Se realiza conteo de entrada y salida de personas, una vez llegado al número máximo permitido, se cerrará el acceso. Para poder ingresar así sea 1 persona más, se pagará una multa de $2000.00 al momento. El evento dará por concluido si llegase a 150 personas por indicaciones de protección civil.",
                "El evento tiene una duración de 4 horas. La hora extra tiene un costo de $1800.00. Al finalizar su evento tiene 25 minutos de consideración para desalojar. En caso de exceder los 30 minutos será considerado hora extra.",
                "No se permite la introducción de envases de vidrio y está PROHIBIDO EL CONSUMO DE ALIMENTOS EN JUEGOS, los desechables y el hielo no están incluidos.",
                "Es OBLIGATORIO el uso de calcetines en los juegos, pueden ser los de su uso personal.",
                "EL CONSUMO DE ALCOHOL queda estrictamente PROHIBIDO dentro de las instalaciones, así como también en el área de estacionamiento. Nos encontramos en monitoreo, evítenos la pena de llamarle la atención.",
                "Los menores deben de estar siempre vigilados por un adulto, no nos hacemos responsables de accidentes o lesiones. Así mismo se deberán de respetar las indicaciones y normas de seguridad de cada juego e instalaciones.",
                "No se permiten el uso de confeti, slime, plumones, pinturas, plastilina o stickers, así como tampoco el uso de espumas, burbujas o pirotecnia.",
                "No se permiten la entrada de MASCOTAS, TABACO, VAPE o grupos de música en vivo.",
                "Nanos Land no se hace responsable por fallas de suministro de energía eléctrica por parte de la Comisión Federal De Electricidad. Nanos Land no cuenta con planta de luz."
            };

            for (String c : clausulas) {
                // Interlineado justo (el de omisión es 1.5 veces la letra): las cláusulas son lo más largo.
                ListItem item = new ListItem(e.de(10.5f), " " + c, smallFont);
                item.setAlignment(Element.ALIGN_JUSTIFIED);
                list.add(item);
            }
            document.add(list);
            
            // PROTESTAMOS LO NECESARIO y las firmas, al pie de la hoja.
            PdfPTable cierre = new PdfPTable(2);
            cierre.setTotalWidth(document.right() - document.left());
            cierre.setLockedWidth(true);
            PdfPCell protesto = new PdfPCell(new Phrase("PROTESTAMOS LO NECESARIO", subtitleFont));
            protesto.setColspan(2);
            protesto.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
            protesto.setHorizontalAlignment(Element.ALIGN_CENTER);
            protesto.setPaddingBottom(e.de(32));
            cierre.addCell(protesto);
            for (String firma : new String[]{"Salón de fiestas infantiles Nanos Land", "Nombre y firma del contratante"}) {
                PdfPCell celda = new PdfPCell(new Phrase("____________________________________\n" + firma, normalFont));
                celda.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
                celda.setHorizontalAlignment(Element.ALIGN_CENTER);
                cierre.addCell(celda);
            }
            float alto = cierre.getTotalHeight();
            float libre = writer.getVerticalPosition(false) - document.bottom();
            if (libre >= alto + e.de(14)) {
                // Lo que sobre de la hoja queda arriba de las firmas, no abajo.
                cierre.writeSelectedRows(0, -1, document.left(), document.bottom() + alto, writer.getDirectContent());
            } else {
                cierre.setSpacingBefore(e.de(14));
                document.add(cierre);
            }

            document.close();
            return baos.toByteArray();
        } catch (Exception error) {
            try { document.close(); } catch (Exception ignored) {}
            throw new CotizacionException("Error al generar el contrato: " + error.getMessage());
        }
    }

    /**
     * Notas que van en el contrato: las que se capturaron en la cotización o, si no tiene, las del
     * evento. Nulo si no hay ninguna.
     */
    static String notasDelContrato(Cotizacion cotizacion) {
        String notas = cotizacion.getNotas();
        if ((notas == null || notas.isBlank()) && cotizacion.getEvento() != null) {
            notas = cotizacion.getEvento().getNotas();
        }
        return notas == null || notas.isBlank() ? null : notas.trim();
    }

    /** "Sofía (5 años)". */
    private static String festejado(com.mycompany.persistencia.dominio.Evento evento) {
        return com.mycompany.common.util.Festejado.texto(evento.getNombreFestejado(), evento.getEdadFestejado());
    }

    /** Hoja tamaño oficio de México: 21.6 × 34 cm. */
    static final com.lowagie.text.Rectangle OFICIO = new com.lowagie.text.Rectangle(612f, 964f);

    /**
     * Lo contratado en partes (cada una con su hora y especificaciones), igual que lo lleva la
     * logística del evento. No guarda estado: basta una instancia.
     */
    private static final com.example.negocio.logistica.usecase.GenerarLogisticaEventoUseCase LOGISTICA =
        new com.example.negocio.logistica.usecase.GenerarLogisticaEventoUseCase();

    /** Un renglón del horario de servicios: a qué hora llega, qué y lo que se pidió. */
    record ServicioContrato(java.time.LocalTime hora, int cantidad, String nombre, String especificaciones) {

        /** "(80) Bollito", la cantidad solo si es más de uno. */
        String servicio() {
            return (cantidad > 1 ? "(" + cantidad + ") " : "") + nombre;
        }
    }

    /**
     * Lo que entrega el paquete (con las mejoras y la comida), con la hora y las especificaciones
     * capturadas en la cotización, por hora de llegada. Lo que no llega a ninguna hora (canciones
     * NEÓN, calcetines...) no va: ya lo dice la descripción del paquete.
     */
    static java.util.List<ServicioContrato> serviciosDelPaquete(Cotizacion cotizacion) {
        java.util.Map<Long, String> nombres = new java.util.HashMap<>();
        for (PaqueteCotizado.Incluido incluido : PaqueteCotizado.serviciosAEntregar(cotizacion)) {
            if (incluido.servicio() != null) nombres.putIfAbsent(incluido.servicio().getId(), incluido.nombre());
        }
        java.util.List<ServicioContrato> servicios = new java.util.ArrayList<>();
        for (var parte : LOGISTICA.partesContratadas(cotizacion)) {
            if (parte.origen() != com.mycompany.persistencia.enums.OrigenLogistica.PAQUETE) continue;
            if (parte.servicio().grupoDelPedido() == com.mycompany.persistencia.enums.GrupoPedido.NO_SE_PIDE) continue;
            String nombre = nombres.getOrDefault(parte.servicio().getId(), parte.servicio().getNombre());
            servicios.add(new ServicioContrato(parte.hora(), parte.cantidad(), nombre, texto(parte.especificaciones())));
        }
        servicios.sort(POR_HORA);
        return servicios;
    }

    /** Los servicios extra, cada uno con su hora y lo que se pidió, por hora de llegada. */
    static java.util.List<ServicioContrato> serviciosExtra(Cotizacion cotizacion) {
        java.util.List<ServicioContrato> servicios = new java.util.ArrayList<>();
        for (var parte : LOGISTICA.partesContratadas(cotizacion)) {
            if (parte.origen() != com.mycompany.persistencia.enums.OrigenLogistica.EXTRA) continue;
            java.util.List<String> detalle = new java.util.ArrayList<>();
            if (texto(parte.especificaciones()) != null) detalle.add(texto(parte.especificaciones()));
            if (parte.detalle() != null && texto(parte.detalle().getDesgloseOpciones()) != null) {
                detalle.add(texto(parte.detalle().getDesgloseOpciones()));
            }
            servicios.add(new ServicioContrato(parte.hora(), parte.cantidad(), parte.servicio().getNombre(),
                detalle.isEmpty() ? null : String.join(" · ", detalle)));
        }
        servicios.sort(POR_HORA);
        return servicios;
    }

    private static final java.util.Comparator<ServicioContrato> POR_HORA = java.util.Comparator
        .comparing((ServicioContrato s) -> s.hora() == null ? java.time.LocalTime.MAX : s.hora());

    private static void agregarServicios(PdfPTable tabla, String seccion, java.util.List<ServicioContrato> servicios,
                                         Font fuenteSeccion, Font fuente, Escala e) {
        if (servicios.isEmpty()) return;
        PdfPCell titulo = new PdfPCell(new Phrase(seccion, fuenteSeccion));
        titulo.setColspan(3);
        titulo.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        titulo.setPaddingTop(e.de(4));
        titulo.setPaddingBottom(e.de(1));
        tabla.addCell(titulo);
        for (ServicioContrato s : servicios) {
            tabla.addCell(celdaHorario(s.hora() != null ? hora(s.hora()) : "________", fuente, e));
            tabla.addCell(celdaHorario(s.servicio(), fuente, e));
            tabla.addCell(celdaHorario(s.especificaciones() != null ? s.especificaciones() : "", fuente, e));
        }
    }

    private static PdfPCell celdaHorario(String texto, Font fuente, Escala e) {
        PdfPCell celda = new PdfPCell(new Phrase(texto, fuente));
        celda.setBorder(com.lowagie.text.Rectangle.BOTTOM);
        celda.setBorderColor(new java.awt.Color(225, 230, 233));
        celda.setPaddingTop(e.de(1.5f));
        celda.setPaddingBottom(e.de(3));
        return celda;
    }

    /** "4:30 pm". */
    private static String hora(java.time.LocalTime hora) {
        return com.mycompany.common.dtos.ReporteLogisticaSemanalDTO.horaTexto(hora);
    }

    private static String texto(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    /** Título de una sección, con un poco de aire arriba. */
    private static Paragraph titulo(String texto, Font fuente, Escala e) {
        Paragraph titulo = new Paragraph(texto, fuente);
        titulo.setSpacingBefore(e.de(6));
        titulo.setSpacingAfter(e.de(1));
        return titulo;
    }

    /** Margen izquierdo y derecho de la hoja. */
    static final float MARGEN = 32;

    /**
     * Tabla de dos pares etiqueta-valor por renglón. Las columnas de las etiquetas miden lo
     * justo para que la más larga quepa en un renglón ("FESTEJADO (A):" no se parte), y lo
     * demás queda para los datos.
     */
    private static PdfPTable tablaDosColumnas(Font etiqueta, Escala e) throws com.lowagie.text.DocumentException {
        float aire = 2 * e.de(1.5f) + 4;
        float izquierda = anchoTexto("FESTEJADO (A):", etiqueta) + aire;
        float derecha = Math.max(anchoTexto("TELÉFONO:", etiqueta), anchoTexto("DIRECCIÓN:", etiqueta)) + aire;
        float datos = OFICIO.getWidth() - 2 * MARGEN - izquierda - derecha;
        PdfPTable tabla = new PdfPTable(4);
        tabla.setTotalWidth(new float[]{izquierda, datos * 0.5f, derecha, datos * 0.5f});
        tabla.setLockedWidth(true);
        return tabla;
    }

    /** Ancho en puntos que ocupa el texto con esa letra. */
    private static float anchoTexto(String texto, Font fuente) {
        return fuente.getCalculatedBaseFont(false).getWidthPoint(texto, fuente.getSize());
    }

    /**
     * Un par etiqueta-valor (media fila). Sin dato, una línea del ancho de la columna para
     * escribirlo a mano (con guiones bajos se partía en dos renglones).
     */
    private static void addPar(PdfPTable table, String label, String value, Font labelFont, Font valueFont, Escala e) {
        PdfPCell c1 = new PdfPCell(new Phrase(label, labelFont));
        c1.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        c1.setPadding(e.de(1.5f));
        boolean vacio = value == null || value.isBlank();
        PdfPCell c2 = new PdfPCell(new Phrase(vacio ? " " : value, valueFont));
        c2.setBorder(vacio ? com.lowagie.text.Rectangle.BOTTOM : com.lowagie.text.Rectangle.NO_BORDER);
        c2.setBorderColor(java.awt.Color.BLACK);
        c2.setBorderWidth(0.5f);
        c2.setPadding(e.de(1.5f));
        table.addCell(c1);
        table.addCell(c2);
    }

    /**
     * Un par etiqueta-valor que ocupa la fila completa, con el dato seguido de la etiqueta: así
     * una etiqueta larga ("DESCUENTO ESPECIAL:") no se parte en dos renglones.
     */
    private static void addFila(PdfPTable table, String label, String value, Font labelFont, Font valueFont, Escala e) {
        Phrase fila = new Phrase();
        fila.add(new Chunk(label + " ", labelFont));
        fila.add(new Chunk(value != null ? value : "", valueFont));
        PdfPCell celda = new PdfPCell(fila);
        celda.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        celda.setPadding(e.de(1.5f));
        celda.setColspan(4);
        table.addCell(celda);
    }
    /** Recurso con el logo del negocio (está en los resources de la aplicación). */
    private static final String RECURSO_LOGO = "/Logo Nanos.png";

    /** El logo reducido (el archivo original es de 2000 px); se lee una sola vez. */
    private static volatile java.awt.image.BufferedImage logoReducido;

    /** El logo del negocio ya reducido, o nulo si el recurso no está o no se puede leer. */
    private static java.awt.image.BufferedImage logoReducido() {
        if (logoReducido != null) return logoReducido;
        try (java.io.InputStream in = GenerarContratoUseCase.class.getResourceAsStream(RECURSO_LOGO)) {
            if (in == null) return null;
            java.awt.image.BufferedImage original = javax.imageio.ImageIO.read(in);
            if (original == null) return null;
            // Se reduce antes de incrustarlo para que cada contrato no pese varios megabytes.
            int ancho = 360;
            int alto = Math.max(1, original.getHeight() * ancho / original.getWidth());
            java.awt.image.BufferedImage reducido =
                new java.awt.image.BufferedImage(ancho, alto, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D g = reducido.createGraphics();
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(java.awt.RenderingHints.KEY_RENDERING,
                java.awt.RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(original.getScaledInstance(ancho, alto, java.awt.Image.SCALE_SMOOTH), 0, 0, null);
            g.dispose();
            logoReducido = reducido;
            return reducido;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Celda del encabezado con el logo del negocio, del tamaño indicado. Sin logo, el nombre en
     * texto como antes.
     */
    private static PdfPCell celdaLogo(java.awt.image.BufferedImage reducido, float tamano, Font fuenteTexto) {
        if (reducido != null) {
            try {
                com.lowagie.text.Image logo = com.lowagie.text.Image.getInstance(reducido, null);
                logo.scaleToFit(tamano, tamano);
                return new PdfPCell(logo, false);
            } catch (Exception e) {
                // Se continúa con el nombre en texto.
            }
        }
        return new PdfPCell(new Phrase("NANOS\nLAND", fuenteTexto));
    }
}
