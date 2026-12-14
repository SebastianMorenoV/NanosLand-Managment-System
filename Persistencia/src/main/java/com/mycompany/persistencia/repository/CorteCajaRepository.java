package com.mycompany.persistencia.repository;

import com.mycompany.persistencia.dominio.CorteCaja;
import com.mycompany.persistencia.dominio.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CorteCajaRepository extends JpaRepository<CorteCaja, Long> {

    /** La caja abierta (sin corte), si hay. */
    Optional<CorteCaja> findFirstByCierreIsNullOrderByAperturaDesc();

    boolean existsByFecha(LocalDate fecha);

    Optional<CorteCaja> findByFecha(LocalDate fecha);

    /** Los cortes entre dos días (incluidos), los más recientes primero. */
    @Query("SELECT c FROM CorteCaja c " +
           "LEFT JOIN FETCH c.usuarioApertura " +
           "LEFT JOIN FETCH c.usuarioCierre " +
           "WHERE c.fecha BETWEEN :desde AND :hasta " +
           "ORDER BY c.fecha DESC")
    List<CorteCaja> findEntre(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    /** Antes de eliminar un usuario: sus cortes se conservan, sin quién abrió. */
    @Modifying
    @Query("UPDATE CorteCaja c SET c.usuarioApertura = NULL WHERE c.usuarioApertura = :usuario")
    int quitarUsuarioApertura(@Param("usuario") Usuario usuario);

    /** Antes de eliminar un usuario: sus cortes se conservan, sin quién los hizo. */
    @Modifying
    @Query("UPDATE CorteCaja c SET c.usuarioCierre = NULL WHERE c.usuarioCierre = :usuario")
    int quitarUsuarioCierre(@Param("usuario") Usuario usuario);
}
