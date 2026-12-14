package com.example.negocio.cotizacion.usecase;

import static com.example.negocio.Fixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;

import com.mycompany.common.dtos.DatosServicioPaqueteDTO;
import com.mycompany.persistencia.dominio.Cliente;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.dominio.CotizacionMejora;
import com.mycompany.persistencia.dominio.DetalleCotizacion;
import com.mycompany.persistencia.dominio.Evento;
import com.mycompany.persistencia.dominio.Paquete;
import com.mycompany.persistencia.dominio.Servicio;
import com.mycompany.persistencia.enums.CategoriaServicio;
import com.mycompany.persistencia.enums.TurnoEvento;
import com.mycompany.persistencia.repository.CotizacionRepository;
import com.mycompany.persistencia.repository.PagoRepository;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** El contrato lleva la hora de llegada y lo que se pidió de cada servicio, y cabe en una hoja oficio. */
@ExtendWith(MockitoExtension.class)
class ContratoHorarioServiciosTest {

    @Mock CotizacionRepository cotizacionRepository;
    @Mock PagoRepository pagoRepository;

    GenerarContratoUseCase contrato;
    Cotizacion cot;

    Servicio hamburguesa = comida(42, "Hamburguesa con papas");
    Servicio mesero = servicio(1, "Mesero(a)", 500, CategoriaServicio.EXTRA);
    Servicio vitrolero = servicio(17, "Vitrolero de agua fresca", 300, CategoriaServicio.EXTRA);
    Servicio refresco = servicio(18, "Refresco de sabor 3L", 70, CategoriaServicio.EXTRA);
    Servicio payasita = servicio(34, "Payasita (2 horas)", 0, CategoriaServicio.INCLUIDO);
    Servicio payasita3 = servicio(74, "Payasita ARCOÍRIS (3 horas) con pintacaritas", 1200, CategoriaServicio.EXTRA);
    Servicio canciones = servicio(9, "4 canciones NEÓN", 0, CategoriaServicio.EXTRA);
    Servicio calcetines = servicio(10, "Calcetín antiderrapante", 25, CategoriaServicio.EXTRA);
    Servicio bollito = servicio(28, "Bollito", 12, CategoriaServicio.EXTRA);
    Servicio pinata = servicio(2, "Piñata", 400, CategoriaServicio.EXTRA);
    Servicio horaExtra = servicio(12, "1 hora extra", 1800, CategoriaServicio.EXTRA);

    @BeforeEach
    void setUp() {
        contrato = new GenerarContratoUseCase(cotizacionRepository, pagoRepository);
        Paquete neon = paqueteConTabla(4, "Paquete Neón");
        neon.setDescripcion("Todo lo de la renta, más: 2 meseros, vitrolero de agua fresca, 10 refrescos de 3L, payasita 2 horas, "
            + "NEÓN libre, 80 bollitos, decoración de 4 m de mesa principal, 50 pares de calcetines.");
        incluido(neon, mesero, 2);
        incluido(neon, vitrolero, 1);
        incluido(neon, refresco, 10);
        incluido(neon, payasita, 1);
        incluido(neon, canciones, 1);
        incluido(neon, calcetines, 50);
        incluido(neon, bollito, 80);
        cot = cotizacion(50, neon, hamburguesa, 80, 23000.0);
        cot.setTotal(23000);
        PaqueteCotizado.guardarCopia(cot);
        Cliente cliente = new Cliente();
        cliente.setNombre("Ana López");
        cliente.setTelefono("6441234567");
        cot.setCliente(cliente);
        Evento evento = new Evento();
        evento.setFecha(LocalDate.now().plusDays(20));
        evento.setTurno(TurnoEvento.VESPERTINO);
        evento.setHoraInicio(LocalTime.of(16, 0));
        evento.setHoraFin(LocalTime.of(20, 0));
        evento.setNombreFestejado("Sofía");
        evento.setCotizacion(cot);
        cot.setEvento(evento);
        lenient().when(cotizacionRepository.findById(50L)).thenReturn(Optional.of(cot));
        lenient().when(pagoRepository.findByCotizacionId(50L)).thenReturn(List.of());
    }

    private static DatosServicioPaqueteDTO datos(long servicioId, int hora, int minuto, String especificaciones) {
        return new DatosServicioPaqueteDTO(servicioId, LocalTime.of(hora, minuto), especificaciones);
    }

    private DetalleCotizacion extra(Servicio servicio, int cantidad, LocalTime hora, String especificaciones) {
        DetalleCotizacion d = com.example.negocio.Fixtures.extra(cot, servicio, cantidad, servicio.getPrecio());
        d.setHoraSugerida(hora);
        d.setEspecificacionesCliente(especificaciones);
        return d;
    }

    private PdfReader pdf() throws Exception {
        return new PdfReader(contrato.generarContrato(50L));
    }

    private String texto() throws Exception {
        PdfReader reader = pdf();
        StringBuilder sb = new StringBuilder();
        PdfTextExtractor extractor = new PdfTextExtractor(reader);
        for (int pagina = 1; pagina <= reader.getNumberOfPages(); pagina++) {
            sb.append(extractor.getTextFromPage(pagina)).append(' ');
        }
        reader.close();
        return sb.toString().replaceAll("\\s+", " ");
    }

    @Test
    void loDelPaqueteVaConSuHoraYEspecificacionesPorHoraDeLlegada() {
        DatosPaqueteCotizacion.guardar(cot, List.of(
            datos(34, 17, 30, null),
            datos(17, 15, 30, "Jamaica"),
            datos(18, 15, 30, "5 coca y 5 naranja"),
            datos(42, 18, 0, "10 sin cebolla")));

        var servicios = GenerarContratoUseCase.serviciosDelPaquete(cot);

        assertThat(servicios).extracting(s -> s.hora() == null ? "sin hora" : s.hora().toString(),
                GenerarContratoUseCase.ServicioContrato::servicio)
            .containsExactly(
                org.assertj.core.groups.Tuple.tuple("15:30", "Vitrolero de agua fresca"),
                org.assertj.core.groups.Tuple.tuple("15:30", "(10) Refresco de sabor 3L"),
                org.assertj.core.groups.Tuple.tuple("17:30", "Payasita (2 horas)"),
                org.assertj.core.groups.Tuple.tuple("18:00", "(80) Hamburguesa con papas"),
                org.assertj.core.groups.Tuple.tuple("sin hora", "(2) Mesero(a)"),
                org.assertj.core.groups.Tuple.tuple("sin hora", "(80) Bollito"));
    }

    @Test
    void loQueNoLlegaANingunaHoraNoVaEnElHorario() {
        assertThat(GenerarContratoUseCase.serviciosDelPaquete(cot))
            .extracting(GenerarContratoUseCase.ServicioContrato::nombre)
            .doesNotContain("4 canciones NEÓN", "Calcetín antiderrapante");
    }

    @Test
    void laMejoraVaConLaHoraDelServicioQueReemplaza() {
        CotizacionMejora mejora = new CotizacionMejora();
        mejora.setCotizacion(cot);
        mejora.setServicioOriginal(payasita);
        mejora.setNombreOriginal(payasita.getNombre());
        mejora.setServicioMejora(payasita3);
        mejora.setNombreMejora(payasita3.getNombre());
        mejora.setPrecio(350);
        cot.getMejoras().add(mejora);
        DatosPaqueteCotizacion.guardar(cot, List.of(datos(34, 16, 0, "Temática sirenas")));

        assertThat(GenerarContratoUseCase.serviciosDelPaquete(cot))
            .filteredOn(s -> s.hora() != null).singleElement()
            .satisfies(s -> {
                assertThat(s.nombre()).isEqualTo("Payasita ARCOÍRIS (3 horas) con pintacaritas");
                assertThat(s.especificaciones()).isEqualTo("Temática sirenas");
            });
    }

    @Test
    void losExtrasVanConSuHoraYLoQueSePidio() {
        extra(pinata, 1, LocalTime.of(18, 30), "Paw Patrol");
        DetalleCotizacion bollitos = extra(bollito, 40, LocalTime.of(15, 0), null);
        bollitos.setDesgloseOpciones("20 fresa / 20 cajeta");
        extra(horaExtra, 1, null, null);

        var servicios = GenerarContratoUseCase.serviciosExtra(cot);

        assertThat(servicios).extracting(GenerarContratoUseCase.ServicioContrato::servicio,
                GenerarContratoUseCase.ServicioContrato::especificaciones)
            .containsExactly(
                org.assertj.core.groups.Tuple.tuple("(40) Bollito", "20 fresa / 20 cajeta"),
                org.assertj.core.groups.Tuple.tuple("Piñata", "Paw Patrol"),
                org.assertj.core.groups.Tuple.tuple("1 hora extra", null));
    }

    /** El lector de PDF junta las celdas de una tabla sin espacios: se compara sin ellos. */
    private static String sinEspacios(String texto) {
        return texto.replace(" ", "");
    }

    @Test
    void elContratoMuestraElHorarioYDejaElEspacioDeLaHoraQueFalta() throws Exception {
        DatosPaqueteCotizacion.guardar(cot, List.of(datos(17, 15, 30, "Jamaica")));
        extra(pinata, 1, LocalTime.of(18, 30), "Paw Patrol");

        String texto = sinEspacios(texto());

        assertThat(texto).contains(sinEspacios("HORARIO DE SERVICIOS"));
        assertThat(texto).contains(sinEspacios("Incluido en su paquete 3:30 pm Vitrolero de agua fresca Jamaica"));
        assertThat(texto).contains(sinEspacios("________ (2) Mesero(a)"));
        assertThat(texto).contains(sinEspacios("Extras contratados 6:30 pm Piñata Paw Patrol"));
        assertThat(texto).contains(sinEspacios("HORARIO: 4:00 pm a 8:00 pm"));
        assertThat(texto).doesNotContain("Nota:");
    }

    @Test
    void losDatosDelClienteVanEnDosRenglones() throws Exception {
        String texto = sinEspacios(texto());

        // Nombre y teléfono en un renglón; festejado y dirección en el otro.
        assertThat(texto).contains(sinEspacios("NOMBRE: Ana López TELÉFONO: 6441234567 FESTEJADO (A): Sofía DIRECCIÓN:"));
    }

    @Test
    void esTamanoOficio() throws Exception {
        PdfReader reader = pdf();
        var hoja = reader.getPageSize(1);
        reader.close();

        // 21.6 × 34 cm
        assertThat(hoja.getWidth()).isEqualTo(612f);
        assertThat(hoja.getHeight()).isEqualTo(964f);
    }

    @Test
    void unContratoCargadoCabeEnUnaSolaHoja() throws Exception {
        cargarMucho();

        PdfReader reader = pdf();
        int paginas = reader.getNumberOfPages();
        reader.close();

        assertThat(paginas).isEqualTo(1);
    }

    @Test
    void unContratoCortoLlenaLaHojaConLetraMasGrande() throws Exception {
        float corto = letraMasChica();
        cargarMucho();
        float cargado = letraMasChica();

        // El corto no se queda arriba con la hoja medio vacía: sale con letra más grande.
        assertThat(corto).isGreaterThan(cargado);
        assertThat(corto).isGreaterThan(8.5f);
    }

    @Test
    void llevaLasFirmas() throws Exception {
        String texto = sinEspacios(texto());

        assertThat(texto).contains(sinEspacios("PROTESTAMOS LO NECESARIO"));
        assertThat(texto).contains(sinEspacios("Nombre y firma del contratante"));
    }

    /** El tamaño de la letra más chica de la hoja (la de las cláusulas). */
    private float letraMasChica() throws Exception {
        PdfReader reader = pdf();
        String contenido = new String(reader.getPageContent(1), java.nio.charset.StandardCharsets.ISO_8859_1);
        reader.close();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("/F\\d+ ([0-9.]+) Tf").matcher(contenido);
        float menor = Float.MAX_VALUE;
        while (m.find()) menor = Math.min(menor, Float.parseFloat(m.group(1)));
        return menor;
    }

    /** Un contrato con todo: horas, mejora, seis extras y notas. */
    private void cargarMucho() {
        CotizacionMejora mejora = new CotizacionMejora();
        mejora.setCotizacion(cot);
        mejora.setServicioOriginal(payasita);
        mejora.setNombreOriginal(payasita.getNombre());
        mejora.setServicioMejora(payasita3);
        mejora.setNombreMejora(payasita3.getNombre());
        mejora.setPrecio(350);
        cot.getMejoras().add(mejora);
        List<DatosServicioPaqueteDTO> todos = new ArrayList<>();
        todos.add(datos(1, 15, 30, "Uniforme blanco, llegan a acomodar mesas"));
        todos.add(datos(17, 15, 30, "Jamaica"));
        todos.add(datos(18, 15, 30, "4 coca, 3 naranja, 3 manzana"));
        todos.add(datos(34, 16, 30, "Temática sirenas, que traiga burbujas"));
        todos.add(datos(28, 15, 0, "40 chocolate y 40 vainilla, sin chispas"));
        todos.add(datos(42, 18, 0, "10 sin cebolla y 5 sin catsup"));
        DatosPaqueteCotizacion.guardar(cot, todos);
        extra(pinata, 1, LocalTime.of(18, 30), "Paw Patrol, rellena de dulces sin picante");
        extra(bollito, 40, LocalTime.of(15, 0), "Rellenos de cajeta").setDesgloseOpciones("20 fresa / 20 cajeta");
        extra(servicio(67, "Centro de mesa (globos y base de acrílico)", 110, CategoriaServicio.EXTRA), 10,
            LocalTime.of(14, 0), "Dorado y azul");
        extra(servicio(24, "Servicio de café (40 vasos)", 450, CategoriaServicio.EXTRA), 1, LocalTime.of(17, 0), "Con canela");
        extra(servicio(69, "Mampara de recepción (recibidor)", 1200, CategoriaServicio.EXTRA), 1,
            LocalTime.of(13, 0), "Sirenas, tonos aqua y lila");
        extra(horaExtra, 1, null, null);
        cot.setNotas("Traen su propio pastel. La abuelita llega en silla de ruedas: dejar libre la entrada.");
    }

    @Test
    void elFestejadoVaConSuEdad() throws Exception {
        cot.getEvento().setEdadFestejado(5);

        assertThat(sinEspacios(texto())).contains(sinEspacios("FESTEJADO (A): Sofía (5 años)"));
    }
}
