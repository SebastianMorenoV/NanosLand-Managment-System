package com.mycompany.persistencia.enums;

/**
 * Estado lógico de la ejecución de un evento (independiente del estado de la cotización financiera).
 */
public enum EstadoEvento {
    TENTATIVO,    // Creado junto con la cotización en borrador
    CONFIRMADO,   // El anticipo mínimo fue pagado, bloquea la fecha
    EN_CURSO,     // El día del evento ha llegado y está sucediendo
    FINALIZADO,   // El evento terminó satisfactoriamente
    // Al cancelar, el cliente pierde lo que ya pagó y no se le cobra el resto; la fecha
    // queda libre para ofrecerla a otro cliente.
    CANCELADO,    // El evento fue cancelado con anticipación
    CANCELADO_TARDIO // El evento fue cancelado 1 día antes o el mismo día
}
