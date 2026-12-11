package com.example.negocio.cotizacion.usecase;

import com.mycompany.common.dtos.DetalleCotizacionDTO;
import com.mycompany.common.dtos.MejoraServicioDTO;
import com.mycompany.persistencia.enums.TipoDescuento;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Total estimado que muestra la pantalla de cotización mientras se captura.
 * El total que se guarda lo calculan Crear/ModificarCotizacionUseCase con la misma regla ({@link TotalCotizacion}).
 */
@Service
public class CalcularTotalCotizacionUseCase {

    /**
     * @param precioPaquete   precio del paquete según CalcularPrecioPaqueteUseCase (0 si aún no se elige)
     * @param serviciosExtras renglones de servicios extra, cada uno con su precio unitario y cantidad
     * @param mejoras         mejoras al paquete, cada una con la diferencia que se cobra
     * @param tipoDescuento   tipo del descuento especial, o null si no lleva
     * @param valorDescuento  porcentaje o pesos del descuento especial, o null
     */
    public TotalCotizacion ejecutar(double precioPaquete, List<DetalleCotizacionDTO> serviciosExtras,
                                    List<MejoraServicioDTO> mejoras, TipoDescuento tipoDescuento, Double valorDescuento) {
        return TotalCotizacion.de(precioPaquete, ExtrasCotizacion.subtotal(serviciosExtras),
                MejorasCotizacion.subtotal(mejoras), tipoDescuento, valorDescuento);
    }
}
