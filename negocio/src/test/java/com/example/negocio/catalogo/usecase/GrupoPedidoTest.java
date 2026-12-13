package com.example.negocio.catalogo.usecase;

import static com.example.negocio.Fixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.mycompany.persistencia.dominio.Servicio;
import com.mycompany.persistencia.enums.CategoriaServicio;
import com.mycompany.persistencia.enums.GrupoPedido;
import com.mycompany.persistencia.repository.PaquetePrecioRepository;
import com.mycompany.persistencia.repository.PaqueteServicioRepository;
import com.mycompany.persistencia.repository.ServicioRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GrupoPedidoTest {

    @Mock ServicioRepository servicioRepository;
    @Mock PaqueteServicioRepository paqueteServicioRepository;
    @Mock PaquetePrecioRepository paquetePrecioRepository;

    /** Nombres del catálogo real y el grupo del cuaderno que les toca. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "Mesero(a)|MESERAS",
        "Piñata|PINATA",
        "Bollito relleno|BOLLITOS",
        "Payasita (2 horas)|PAYASITAS",
        "Payasita ARCOÍRIS (3 horas) con pintacaritas|PAYASITAS",
        "Show PAYASITO KIKI|PAYASITAS",
        "Payasita pintacaritas NEÓN (1 hora)|PINTACARITAS",
        "Pintacaritas NEÓN MIAU (1 hora)|PINTACARITAS",
        "Decoración de mesa principal (4 m)|DECORACION",
        "Mampara de repisas con media guía de globos|DECORACION",
        "Centro de mesa (globos y base de acrílico)|CENTROS_MESA",
        "Refresco coca 3L|REFRESCOS",
        "Barra de snack (80 vasos)|BARRA",
        "Servicio de café (40 vasos)|CAFE",
        "Vitrolero de agua fresca|AGUA",
        "Hamburguesa mini con papas (mínimo 20)|COMIDA",
        "Hot dog con papas extra|COMIDA",
        "1 hora extra|NO_SE_PIDE",
        "Invitación digital|NO_SE_PIDE",
        "NEÓN libre (todo el evento)|NO_SE_PIDE",
        "Pastel 15 personas|OTROS",
        "BRIncolin|OTROS"
    })
    void seProponePorElNombre(String nombre, GrupoPedido esperado) {
        assertThat(GrupoPedido.proponer(nombre, CategoriaServicio.EXTRA)).isEqualTo(esperado);
    }

    @Test
    void lasComidasVanEnComida() {
        assertThat(GrupoPedido.proponer("Tacos de asada (3)", CategoriaServicio.COMIDA)).isEqualTo(GrupoPedido.COMIDA);
        assertThat(GrupoPedido.proponer("Barbacoa", CategoriaServicio.COMIDA)).isEqualTo(GrupoPedido.COMIDA);
    }

    @Test
    void alCrearSinGrupoSeProponeYElElegidoSeRespeta() {
        GestionarServicioUseCase servicios = new GestionarServicioUseCase(servicioRepository, paqueteServicioRepository, paquetePrecioRepository);
        when(servicioRepository.save(any(Servicio.class))).thenAnswer(i -> i.getArgument(0));

        assertThat(servicios.crearServicio("Bollito de vainilla", 12, null, CategoriaServicio.EXTRA).getGrupoPedido())
                .isEqualTo(GrupoPedido.BOLLITOS);
        assertThat(servicios.crearServicio("Pastel 30 personas", 900, null, CategoriaServicio.EXTRA, GrupoPedido.BOLLITOS)
                .getGrupoPedido()).isEqualTo(GrupoPedido.BOLLITOS);
    }

    @Test
    void alEditarSinGrupoConservaElQueTenia() {
        GestionarServicioUseCase servicios = new GestionarServicioUseCase(servicioRepository, paqueteServicioRepository, paquetePrecioRepository);
        Servicio pastel = servicio(27, "Pastel 15 personas", 450, CategoriaServicio.EXTRA);
        pastel.setGrupoPedido(GrupoPedido.BOLLITOS);
        when(servicioRepository.findById(27L)).thenReturn(Optional.of(pastel));
        when(servicioRepository.save(any(Servicio.class))).thenAnswer(i -> i.getArgument(0));

        assertThat(servicios.actualizarServicio(27L, "Pastel 20 personas", 500, null, CategoriaServicio.EXTRA).getGrupoPedido())
                .isEqualTo(GrupoPedido.BOLLITOS);
    }

    @Test
    void laCorreccionAlArrancarLlenaSoloLosQueNoTienen() {
        Servicio bollito = servicio(28, "Bollito", 12, CategoriaServicio.EXTRA);
        Servicio pinata = servicio(2, "Piñata", 400, CategoriaServicio.EXTRA);
        when(servicioRepository.findByGrupoPedidoIsNull()).thenReturn(List.of(bollito, pinata));

        int completados = new CompletarGrupoPedidoUseCase(servicioRepository).completar();

        assertThat(completados).isEqualTo(2);
        assertThat(bollito.getGrupoPedido()).isEqualTo(GrupoPedido.BOLLITOS);
        assertThat(pinata.getGrupoPedido()).isEqualTo(GrupoPedido.PINATA);
    }
}
