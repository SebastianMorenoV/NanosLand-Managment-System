package com.example.negocio.catalogo.usecase;

import com.mycompany.persistencia.dominio.Servicio;
import com.mycompany.persistencia.repository.ServicioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Corrección al arrancar: a los servicios de antes del «grupo del pedido» les asigna el que se
 * propone por su nombre (bollitos, payasitas, comida...). Solo llena los que no tienen: si después
 * se cambia uno en Servicios, se respeta, y si se vuelve a ejecutar no hace nada.
 */
@Service
@RequiredArgsConstructor
public class CompletarGrupoPedidoUseCase {

    private final ServicioRepository servicioRepository;

    /** @return cuántos servicios recibieron su grupo */
    @Transactional
    public int completar() {
        int completados = 0;
        for (Servicio servicio : servicioRepository.findByGrupoPedidoIsNull()) {
            servicio.setGrupoPedido(servicio.grupoDelPedido());
            completados++;
        }
        return completados;
    }
}
