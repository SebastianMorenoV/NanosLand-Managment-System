/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.mycompany.persistencia.repository;

import com.mycompany.persistencia.dominio.CargoExtra;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/**
 *
 * @author skyro
 */
public interface CargoExtraRepository extends JpaRepository<CargoExtra, Long>{
    List<CargoExtra> findByEventoId(Long eventoId);

    /**
     * Total de cargos extra de cada evento dado, en una sola consulta.
     * Cada renglón es {id del evento, suma de sus cargos}; los que no tienen cargos no salen.
     */
    @Query("SELECT c.evento.id, SUM(c.subtotal) FROM CargoExtra c " +
           "WHERE c.evento.id IN :ids GROUP BY c.evento.id")
    List<Object[]> sumarPorEvento(@Param("ids") Collection<Long> ids);
}
