package com.example.negocio.precio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.negocio.exception.CotizacionException;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.enums.TipoDescuento;
import org.junit.jupiter.api.Test;

class DescuentoEspecialTest {

    @Test
    void porcentajeDelSubtotalRedondeadoACentavos() {
        assertThat(DescuentoEspecial.monto(TipoDescuento.PORCENTAJE, 10.0, 24550)).isEqualTo(2455);
        assertThat(DescuentoEspecial.monto(TipoDescuento.PORCENTAJE, 7.5, 1000.10)).isEqualTo(75.01);
    }

    @Test
    void montoFijoNuncaPasaDelSubtotal() {
        assertThat(DescuentoEspecial.monto(TipoDescuento.MONTO_FIJO, 500.0, 9800)).isEqualTo(500);
        assertThat(DescuentoEspecial.monto(TipoDescuento.MONTO_FIJO, 12000.0, 9800)).isEqualTo(9800);
    }

    @Test
    void sinDescuentoNoDescuentaNada() {
        assertThat(DescuentoEspecial.monto(null, null, 9800)).isZero();
        assertThatCode(() -> DescuentoEspecial.validar(null, null, null, 9800)).doesNotThrowAnyException();
        assertThatCode(() -> DescuentoEspecial.validar("  ", null, null, 9800)).doesNotThrowAnyException();
    }

    @Test
    void pideElMotivo() {
        assertThatThrownBy(() -> DescuentoEspecial.validar(" ", TipoDescuento.PORCENTAJE, 10.0, 9800))
                .isInstanceOf(CotizacionException.class)
                .hasMessageContaining("motivo");
    }

    @Test
    void pideCuanto() {
        assertThatThrownBy(() -> DescuentoEspecial.validar("Conocido", TipoDescuento.MONTO_FIJO, null, 9800))
                .isInstanceOf(CotizacionException.class)
                .hasMessageContaining("de cuánto");
        assertThatThrownBy(() -> DescuentoEspecial.validar("Conocido", TipoDescuento.MONTO_FIJO, 0.0, 9800))
                .isInstanceOf(CotizacionException.class);
    }

    @Test
    void noDescuentaDeMas() {
        assertThatThrownBy(() -> DescuentoEspecial.validar("Conocido", TipoDescuento.PORCENTAJE, 120.0, 9800))
                .isInstanceOf(CotizacionException.class)
                .hasMessageContaining("100");
        assertThatThrownBy(() -> DescuentoEspecial.validar("Conocido", TipoDescuento.MONTO_FIJO, 9800.01, 9800))
                .isInstanceOf(CotizacionException.class)
                .hasMessageContaining("mayor que el total");
        assertThatCode(() -> DescuentoEspecial.validar("Conocido", TipoDescuento.MONTO_FIJO, 9799.99, 9800))
                .doesNotThrowAnyException();
    }

    @Test
    void noPuedeDejarLaCotizacionEnCero() {
        // Sin total no hay anticipo, y sin anticipo la cotización nunca se confirma.
        assertThatThrownBy(() -> DescuentoEspecial.validar("Cortesía", TipoDescuento.MONTO_FIJO, 9800.0, 9800))
                .isInstanceOf(CotizacionException.class)
                .hasMessageContaining("$0");
        assertThatThrownBy(() -> DescuentoEspecial.validar("Cortesía", TipoDescuento.PORCENTAJE, 100.0, 9800))
                .isInstanceOf(CotizacionException.class)
                .hasMessageContaining("$0");
        assertThatCode(() -> DescuentoEspecial.validar("Conocido", TipoDescuento.PORCENTAJE, 99.99, 9800))
                .doesNotThrowAnyException();
    }

    @Test
    void conSubtotalEnCeroElPorcentajeNoDescuentaNada() {
        // Aún sin paquete elegido: no hay nada que rebajar, pero tampoco es un error del descuento.
        assertThatCode(() -> DescuentoEspecial.validar("Conocido", TipoDescuento.PORCENTAJE, 10.0, 0))
                .doesNotThrowAnyException();
        assertThat(DescuentoEspecial.monto(TipoDescuento.PORCENTAJE, 10.0, 0)).isZero();
    }

    @Test
    void laDescripcionLlevaElPorcentaje() {
        Cotizacion c = new Cotizacion();
        DescuentoEspecial.guardarEn(c, "  Conocido de la familia ", TipoDescuento.PORCENTAJE, 10.0, 2455);
        assertThat(DescuentoEspecial.descripcion(c)).isEqualTo("Conocido de la familia (10%)");

        DescuentoEspecial.guardarEn(c, "Vecina", TipoDescuento.MONTO_FIJO, 500.0, 500);
        assertThat(DescuentoEspecial.descripcion(c)).isEqualTo("Vecina");

        DescuentoEspecial.guardarEn(c, null, null, null, 0);
        assertThat(c.tieneDescuentoEspecial()).isFalse();
        assertThat(c.getDescuentoEspecialMotivo()).isNull();
        assertThat(DescuentoEspecial.descripcion(c)).isNull();
    }
}
