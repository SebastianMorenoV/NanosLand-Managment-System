package com.mycompany.common.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

/**
 * Hora de llegada y especificaciones de un servicio que incluye el paquete (o de la comida),
 * capturadas en la cotización. {@code servicioId} es el servicio que incluye el paquete, aunque
 * se entregue una mejora en su lugar.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DatosServicioPaqueteDTO {
    private Long servicioId;
    private LocalTime horaLlegada;
    private String especificaciones;
}
