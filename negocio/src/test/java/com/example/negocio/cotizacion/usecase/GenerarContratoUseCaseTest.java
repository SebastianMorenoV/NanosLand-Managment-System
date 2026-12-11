package com.example.negocio.cotizacion.usecase;

import static com.example.negocio.Fixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;

import com.example.negocio.precio.DescuentoEspecial;
import com.mycompany.persistencia.dominio.Cliente;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.dominio.CotizacionMejora;
import com.mycompany.persistencia.dominio.Evento;
import com.mycompany.persistencia.dominio.Paquete;
import com.mycompany.persistencia.dominio.Servicio;
import com.mycompany.persistencia.enums.CategoriaServicio;
import com.mycompany.persistencia.enums.TipoDescuento;
import com.mycompany.persistencia.enums.TurnoEvento;
import com.mycompany.persistencia.repository.CotizacionRepository;
import com.mycompany.persistencia.repository.PagoRepository;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GenerarContratoUseCaseTest {

    @Mock CotizacionRepository cotizacionRepository;
    @Mock PagoRepository pagoRepository;

    GenerarContratoUseCase contrato;
    Cotizacion cot;

    Servicio payasita = servicio(21, "Payasita (2 horas)", 0, CategoriaServicio.INCLUIDO);
    Servicio payasita3 = servicio(30, "Payasita ARCOÍRIS (3 horas) con pintacaritas", 1200, CategoriaServicio.EXTRA);

    @BeforeEach
    void setUp() {
        contrato = new GenerarContratoUseCase(cotizacionRepository, pagoRepository);
        Paquete renta = paqueteFijo(1, "Renta de local", 9800);
        incluido(renta, payasita, 1);
        cot = cotizacion(50, renta, null, null, 9800.0);
        cot.setTotal(9800);
        PaqueteCotizado.guardarCopia(cot);
        Cliente cliente = new Cliente();
        cliente.setNombre("Ana López");
        cot.setCliente(cliente);
        Evento evento = new Evento();
        evento.setFecha(LocalDate.now().plusDays(20));
        evento.setTurno(TurnoEvento.VESPERTINO);
        evento.setHoraInicio(LocalTime.of(16, 0));
        evento.setHoraFin(LocalTime.of(20, 0));
        evento.setCotizacion(cot);
        cot.setEvento(evento);
        lenient().when(cotizacionRepository.findById(50L)).thenReturn(Optional.of(cot));
        lenient().when(pagoRepository.findByCotizacionId(50L)).thenReturn(List.of());
    }

    /** Texto del contrato en un solo renglón (el PDF parte las líneas largas). */
    private String texto() throws Exception {
        PdfReader reader = new PdfReader(contrato.generarContrato(50L));
        StringBuilder sb = new StringBuilder();
        PdfTextExtractor extractor = new PdfTextExtractor(reader);
        for (int pagina = 1; pagina <= reader.getNumberOfPages(); pagina++) {
            sb.append(extractor.getTextFromPage(pagina)).append(' ');
        }
        reader.close();
        return sb.toString().replaceAll("\\s+", " ");
    }

    @Test
    void llevaLasNotasDeLaCotizacion() throws Exception {
        cot.setNotas("Traen su propio pastel.\nLlegan 30 min antes a decorar.");

        String texto = texto();

        assertThat(texto).contains("Nota: Traen su propio pastel. Llegan 30 min antes a decorar.");
        assertThat(texto).doesNotContain("Nota: ____");
    }

    @Test
    void sinNotasDejaElRenglonParaEscribirlas() throws Exception {
        assertThat(texto()).contains("Nota: ____");
    }

    @Test
    void sinNotasEnLaCotizacionUsaLasDelEvento() {
        cot.getEvento().setNotas("Notas del evento");
        assertThat(GenerarContratoUseCase.notasDelContrato(cot)).isEqualTo("Notas del evento");
        cot.setNotas("  ");
        assertThat(GenerarContratoUseCase.notasDelContrato(cot)).isEqualTo("Notas del evento");
        cot.setNotas("De la cotización");
        assertThat(GenerarContratoUseCase.notasDelContrato(cot)).isEqualTo("De la cotización");
    }

    @Test
    void muestraLasMejorasYElDescuentoEspecial() throws Exception {
        CotizacionMejora mejora = new CotizacionMejora();
        mejora.setCotizacion(cot);
        mejora.setServicioOriginal(payasita);
        mejora.setNombreOriginal(payasita.getNombre());
        mejora.setServicioMejora(payasita3);
        mejora.setNombreMejora(payasita3.getNombre());
        mejora.setPrecio(350);
        cot.getMejoras().add(mejora);
        DescuentoEspecial.guardarEn(cot, "Conocido de la familia", TipoDescuento.PORCENTAJE, 10.0, 1015);
        cot.setTotal(9135);

        String texto = texto();

        assertThat(texto).contains("Mejoras al paquete:");
        assertThat(texto).contains("Payasita ARCOÍRIS (3 horas) con pintacaritas, en lugar de Payasita (2 horas) (+$350.00)");
        assertThat(texto).contains("DESCUENTO ESPECIAL:");
        assertThat(texto).contains("Conocido de la familia (10%): -$1,015.00");
        assertThat(texto).contains("$9,135.00");
    }
}
