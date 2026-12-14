package com.example.negocio.festejado;

import static org.assertj.core.api.Assertions.assertThat;

import com.mycompany.common.dtos.CotizacionDTO;
import com.mycompany.common.util.Festejado;
import org.junit.jupiter.api.Test;

class FestejadoTest {

    @Test
    void nombreConEdad() {
        assertThat(Festejado.texto("Sofía", 5)).isEqualTo("Sofía (5 años)");
        assertThat(Festejado.texto("  Leo ", 1)).isEqualTo("Leo (1 año)");
        assertThat(Festejado.texto("Mateo", 0)).isEqualTo("Mateo (menos de 1 año)");
    }

    @Test
    void soloElNombreOSoloLaEdad() {
        assertThat(Festejado.texto("Sofía", null)).isEqualTo("Sofía");
        assertThat(Festejado.texto("  ", 7)).isEqualTo("7 años");
        assertThat(Festejado.texto(null, null)).isNull();
    }

    @Test
    void laCotizacionLoMuestraJunto() {
        CotizacionDTO dto = new CotizacionDTO();
        dto.setNombreFestejado("Valeria");
        dto.setEdadFestejado(10);

        assertThat(dto.getFestejadoTexto()).isEqualTo("Valeria (10 años)");
    }
}
