package com.mycompany.persistencia.repository;

import com.mycompany.persistencia.dominio.AnotacionBitacora;
import com.mycompany.persistencia.dominio.Usuario;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnotacionBitacoraRepository extends JpaRepository<AnotacionBitacora, Long> {

    /** Anotaciones de un evento (por su cotización), la más reciente primero. */
    @Query("SELECT a FROM AnotacionBitacora a JOIN FETCH a.cotizacion c JOIN FETCH c.cliente "
            + "LEFT JOIN FETCH c.evento LEFT JOIN FETCH a.autor "
            + "WHERE c.id = :cotizacionId ORDER BY a.fechaHora DESC, a.id DESC")
    List<AnotacionBitacora> findDeCotizacion(@Param("cotizacionId") Long cotizacionId);

    /** Anotaciones de los eventos de un cliente, sin las del evento indicado (puede ser nulo). */
    @Query("SELECT a FROM AnotacionBitacora a JOIN FETCH a.cotizacion c JOIN FETCH c.cliente cl "
            + "LEFT JOIN FETCH c.evento LEFT JOIN FETCH a.autor "
            + "WHERE cl.id = :clienteId AND (:excluirCotizacionId IS NULL OR c.id <> :excluirCotizacionId) "
            + "ORDER BY a.fechaHora DESC, a.id DESC")
    List<AnotacionBitacora> findDelCliente(@Param("clienteId") Long clienteId,
                                           @Param("excluirCotizacionId") Long excluirCotizacionId);

    @Query("SELECT COUNT(a) FROM AnotacionBitacora a "
            + "WHERE a.cotizacion.cliente.id = :clienteId "
            + "AND (:excluirCotizacionId IS NULL OR a.cotizacion.id <> :excluirCotizacionId)")
    long contarDelCliente(@Param("clienteId") Long clienteId,
                          @Param("excluirCotizacionId") Long excluirCotizacionId);

    long countByCotizacionId(Long cotizacionId);

    /** Toda la bitácora, la anotación más reciente primero. */
    @Query("SELECT a FROM AnotacionBitacora a JOIN FETCH a.cotizacion c JOIN FETCH c.cliente "
            + "LEFT JOIN FETCH c.evento LEFT JOIN FETCH a.autor "
            + "ORDER BY a.fechaHora DESC, a.id DESC")
    List<AnotacionBitacora> findTodas();

    /** Antes de eliminar un usuario: sus anotaciones se conservan, sin autor. */
    @Modifying
    @Query("UPDATE AnotacionBitacora a SET a.autor = NULL WHERE a.autor = :usuario")
    int quitarAutor(@Param("usuario") Usuario usuario);
}
