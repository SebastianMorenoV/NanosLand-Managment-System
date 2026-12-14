package com.mycompany.persistencia.repository;

import com.mycompany.persistencia.dominio.MovimientoInventario;
import com.mycompany.persistencia.dominio.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MovimientoInventarioRepository extends JpaRepository<MovimientoInventario, Long> {

    /** Los movimientos de un producto, los más recientes primero. */
    @Query("SELECT m FROM MovimientoInventario m " +
           "LEFT JOIN FETCH m.usuario " +
           "LEFT JOIN FETCH m.venta " +
           "WHERE m.producto.id = :productoId " +
           "ORDER BY m.fechaHora DESC, m.id DESC")
    List<MovimientoInventario> findDelProducto(@Param("productoId") Long productoId);

    /** Antes de eliminar un usuario: sus movimientos se conservan, sin autor. */
    @Modifying
    @Query("UPDATE MovimientoInventario m SET m.usuario = NULL WHERE m.usuario = :usuario")
    int quitarUsuario(@Param("usuario") Usuario usuario);
}
