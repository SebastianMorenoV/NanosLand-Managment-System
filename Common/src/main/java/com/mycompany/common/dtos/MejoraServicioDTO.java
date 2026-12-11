package com.mycompany.common.dtos;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Un servicio incluido del paquete que se cambia por otro, cobrando la diferencia que se acordó
 * con el cliente (p. ej. la payasita de 2 horas por la de 3 horas con pintacaritas, +$350).
 */
@Data
@NoArgsConstructor
public class MejoraServicioDTO {
    /** Servicio incluido en el paquete que se mejora. */
    private Long servicioOriginalId;
    private String nombreOriginal;
    /** Servicio que se entrega en su lugar. */
    private Long servicioMejoraId;
    private String nombreMejora;
    /** Lo que se cobra por la mejora (la diferencia pactada; puede ser 0). */
    private double precio;
}
