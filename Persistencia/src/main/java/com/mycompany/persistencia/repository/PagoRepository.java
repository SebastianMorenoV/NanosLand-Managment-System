/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.mycompany.persistencia.repository;

import com.mycompany.persistencia.dominio.Pago;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 *
 * @author skyro
 */
public interface PagoRepository extends JpaRepository<Pago, Long>{

    List<Pago> findByCotizacionId(Long cotizacionId);

    List<Pago> findByFechaHoraBetween(java.time.LocalDateTime inicio, java.time.LocalDateTime fin);

    /**
     * Total pagado de cada cotización dada, en una sola consulta.
     * Cada renglón es {id de la cotización, suma de sus pagos}; las que no tienen pagos no salen.
     */
    @Query("SELECT p.cotizacion.id, SUM(p.cantidad) FROM Pago p " +
           "WHERE p.cotizacion.id IN :ids GROUP BY p.cotizacion.id")
    List<Object[]> sumarPorCotizacion(@Param("ids") java.util.Collection<Long> ids);

    /** Cotizaciones que han recibido al menos un pago. */
    @Query("SELECT DISTINCT p.cotizacion.id FROM Pago p WHERE p.cotizacion IS NOT NULL")
    List<Long> findCotizacionIdsConPagos();

    /**
     * Verifica si ya existe un pago con el folio dado.
     * Usado en generarFolioPago() para garantizar unicidad ante race conditions.
     */
    boolean existsByFolioPago(String folioPago);

    /**
     * Cuenta los pagos cuyo folio pertenece al año indicado.
     * Permite inicializar la secuencia por año sin depender del COUNT global,
     * evitando colisiones al cruzar el año nuevo.
     */
    @Query("SELECT COUNT(p) FROM Pago p WHERE p.folioPago LIKE CONCAT('PAY-', :anio, '-%')")
    long contarPagosPorAnio(@Param("anio") int anio);
}
