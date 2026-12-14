package com.mycompany.persistencia.dominio;

import com.mycompany.persistencia.enums.EtiquetaBitacora;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * Anotación privada de la bitácora de un evento: cómo eran los anfitriones, qué
 * proveedores llevaron, qué pasó... Solo se consulta en el sistema; nunca sale en
 * el contrato, el comprobante ni otro documento.
 * <p>
 * Va ligada a la cotización y no al evento: al eliminar un borrador se borra su
 * evento, pero la cotización se conserva, y con ella sus anotaciones.
 */
@Entity
@Table(name = "bitacora_eventos")
@Getter
@Setter
@ToString
@NoArgsConstructor
public class AnotacionBitacora {

    public static final int LARGO_MAXIMO = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cotizacion_id", nullable = false)
    private Cotizacion cotizacion;

    @Column(nullable = false, length = LARGO_MAXIMO)
    private String texto;

    /**
     * Nula si se guardó sin etiqueta. varchar y no ENUM nativo: ddl-auto=update no modifica
     * columnas ENUM existentes, así que una etiqueta nueva no se podría guardar.
     */
    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private EtiquetaBitacora etiqueta;

    /** Quién la escribió. Nulo si ese usuario se eliminó. */
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "autor_id")
    private Usuario autor;

    @Column(name = "fecha_hora", nullable = false)
    private LocalDateTime fechaHora;

    /** Última vez que se corrigió; nula si nunca se ha editado. */
    @Column(name = "fecha_edicion")
    private LocalDateTime fechaEdicion;
}
