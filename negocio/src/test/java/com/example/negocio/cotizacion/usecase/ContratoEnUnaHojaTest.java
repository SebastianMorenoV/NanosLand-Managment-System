package com.example.negocio.cotizacion.usecase;

import static com.example.negocio.Fixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;

import com.example.negocio.precio.DescuentoEspecial;
import com.mycompany.common.dtos.DatosServicioPaqueteDTO;
import com.mycompany.persistencia.dominio.*;
import com.mycompany.persistencia.enums.*;
import com.mycompany.persistencia.repository.CotizacionRepository;
import com.mycompany.persistencia.repository.PagoRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Que el contrato quepa en una hoja oficio aunque sea un paquete Neón con extras, mejoras,
 * descuentos, notas y especificaciones, y que si de plano no cabe salga con letra normal.
 */
@ExtendWith(MockitoExtension.class)
class ContratoEnUnaHojaTest {

    @Mock CotizacionRepository cotizacionRepository;
    @Mock PagoRepository pagoRepository;

    static Servicio s(long id, String nombre, double precio, CategoriaServicio cat, GrupoPedido grupo) {
        Servicio x = servicio(id, nombre, precio, cat);
        x.setGrupoPedido(grupo);
        return x;
    }

    Cotizacion neon(int extras, int largoEspecificacion, String notas, boolean conTodo) {
        Paquete neon = paqueteConTabla(4, "Paquete Neón");
        neon.setDescripcion("Todo lo de la renta, más: 2 meseros, vitrolero de agua fresca, 10 refrescos de 3L, payasita 2 horas, NEÓN libre, 80 bollitos, decoración de 4 m de mesa principal, 50 pares de calcetines, pintacaritas NEÓN 1 hora y barra de snacks (100 vasos).");
        Servicio mesero = s(1, "Mesero(a)", 500, CategoriaServicio.EXTRA, GrupoPedido.MESERAS);
        Servicio agua = s(17, "Vitrolero de agua fresca", 450, CategoriaServicio.EXTRA, GrupoPedido.AGUA);
        Servicio refresco = s(18, "Refresco de sabor 3L", 60, CategoriaServicio.EXTRA, GrupoPedido.REFRESCOS);
        Servicio payasita = s(34, "Payasita (2 horas)", 0, CategoriaServicio.INCLUIDO, GrupoPedido.PAYASITAS);
        Servicio neonLibre = s(8, "NEÓN libre (todo el evento)", 1200, CategoriaServicio.EXTRA, GrupoPedido.NO_SE_PIDE);
        Servicio bollito = s(28, "Bollito", 19, CategoriaServicio.EXTRA, GrupoPedido.BOLLITOS);
        Servicio deco = s(36, "Decoración de mesa principal (4 m)", 0, CategoriaServicio.INCLUIDO, GrupoPedido.DECORACION);
        Servicio calcetin = s(10, "Calcetín antiderrapante", 40, CategoriaServicio.EXTRA, GrupoPedido.NO_SE_PIDE);
        Servicio pinta = s(35, "Payasita pintacaritas NEÓN (1 hora)", 0, CategoriaServicio.INCLUIDO, GrupoPedido.PINTACARITAS);
        Servicio barra = s(15, "Barra de snack (100 vasos)", 3500, CategoriaServicio.EXTRA, GrupoPedido.BARRA);
        incluido(neon, mesero, 2); incluido(neon, agua, 1); incluido(neon, refresco, 10); incluido(neon, payasita, 1);
        incluido(neon, neonLibre, 1); incluido(neon, bollito, 80); incluido(neon, deco, 1); incluido(neon, calcetin, 50);
        incluido(neon, pinta, 1); incluido(neon, barra, 1);
        Servicio comida = comida(43, "Tacos de asada (3)");
        Cotizacion c = cotizacion(50, neon, comida, 120, 37400.0);
        c.setFolio("COT-2026-0031");
        PaqueteCotizado.guardarCopia(c);

        String esp = "Especificaciones de prueba con bastante texto para ver cuánto ocupa en el contrato impreso, ".repeat(10)
                .substring(0, largoEspecificacion);
        List<DatosServicioPaqueteDTO> datos = new ArrayList<>();
        long[] ids = {1, 17, 18, 34, 28, 36, 35, 15};
        int h = 0;
        for (long id : ids) {
            DatosServicioPaqueteDTO d = new DatosServicioPaqueteDTO();
            d.setServicioId(id);
            d.setHoraLlegada(LocalTime.of(15, 30).plusMinutes(15L * h++));
            d.setEspecificaciones(conTodo ? esp : null);
            datos.add(d);
        }
        DatosPaqueteCotizacion.guardar(c, datos);

        String[] nombresExtra = {"Piñata", "Pastel 15 personas", "Mampara en puerta de entrada", "Alfombra roja (5 m, bastones y lona 1.8 m)",
            "Centro de mesa (globos y base de acrílico)", "Invitación digital", "Hamburguesa mini con papas (mínimo 20)",
            "Servicio de café (40 vasos)", "Guía de globos", "Vela para pastel", "Mampara de recepción (recibidor)",
            "Tortita y jugo (mínimo 30)", "Renta de imagen de coroplast", "Charola botanera (10 pzas)", "Sobres para dinero (15) con pluma"};
        for (int i = 0; i < extras; i++) {
            DetalleCotizacion d = extra(c, s(100 + i, nombresExtra[i % nombresExtra.length], 400, CategoriaServicio.EXTRA, null), i % 3 == 0 ? 10 : 1, 400);
            d.setHoraSugerida(LocalTime.of(16, 0).plusMinutes(10L * i));
            d.setEspecificacionesCliente(conTodo ? esp : null);
            d.setDesgloseOpciones(conTodo && i % 2 == 0 ? "5 de fresa, 5 de chocolate" : null);
        }
        if (conTodo) {
            CotizacionMejora m = new CotizacionMejora();
            m.setCotizacion(c);
            m.setServicioOriginal(payasita);
            m.setNombreOriginal(payasita.getNombre());
            Servicio arco = s(74, "Payasita ARCOÍRIS (3 horas) con pintacaritas", 1200, CategoriaServicio.EXTRA, GrupoPedido.PAYASITAS);
            m.setServicioMejora(arco);
            m.setNombreMejora(arco.getNombre());
            m.setPrecio(1200);
            c.getMejoras().add(m);
            c.setDescuentoNombre("Martes y miércoles");
            c.setDescuentoMonto(3740.0);
            c.setPrecioLista(37400.0);
            c.setPrecioPaquete(33660.0);
            DescuentoEspecial.guardarEn(c, "Conocido de la familia", TipoDescuento.PORCENTAJE, 5.0, 2100);
        }
        c.setTotal(45000);
        c.setNotas(notas);

        Cliente cliente = new Cliente();
        cliente.setNombre("María Guadalupe Hernández Valenzuela");
        cliente.setTelefono("6441234567");
        Direccion dir = new Direccion();
        dir.setCalle("Calle Miguel Alemán #1234 entre Jalisco y Nayarit");
        dir.setColonia("Fraccionamiento Valle Verde");
        dir.setCiudad("Cajeme");
        dir.setCodigoPostal("85000");
        cliente.setDireccion(dir);
        c.setCliente(cliente);
        Evento e = new Evento();
        e.setFecha(LocalDate.of(2026, 12, 22));
        e.setTurno(TurnoEvento.VESPERTINO);
        e.setHoraInicio(LocalTime.of(16, 0));
        e.setHoraFin(LocalTime.of(20, 0));
        e.setNombreFestejado("Juanito Alejandro");
        e.setEdadFestejado(8);
        e.setCotizacion(c);
        c.setEvento(e);
        return c;
    }

    int paginas(Cotizacion c) {
        lenient().when(cotizacionRepository.findById(50L)).thenReturn(Optional.of(c));
        Pago p = new Pago();
        p.setCantidad(3000);
        lenient().when(pagoRepository.findByCotizacionId(50L)).thenReturn(List.of(p));
        return GenerarContratoUseCase.paginas(new GenerarContratoUseCase(cotizacionRepository, pagoRepository).generarContrato(50L));
    }

    static final String NOTAS = ("Mesa en recepción. Traen su propio pastel y llegan 30 minutos antes a decorar. La mamá pide "
        + "que la payasita no use pintura en la cara de los bebés. Hay 2 niños alérgicos al cacahuate: avisar a cocina. "
        + "Quieren las mesas en forma de U frente al escenario NEÓN, con globos.").substring(0, 255);

    @Test
    void unNeonSinExtrasCabeEnUnaHoja() {
        assertThat(paginas(neon(0, 0, null, false))).isEqualTo(1);
    }

    @Test
    void unNeonConExtrasNotasYEspecificacionesCabeEnUnaHoja() {
        assertThat(paginas(neon(6, 60, NOTAS, true))).isEqualTo(1);
    }

    @Test
    void elQueDePlanoNoCabeSaleConLetraNormalEnVariasHojas() {
        // 15 extras con especificaciones larguísimas: no cabe ni con la letra más chica.
        assertThat(paginas(neon(15, 300, NOTAS, true))).isGreaterThan(1);
    }
}
