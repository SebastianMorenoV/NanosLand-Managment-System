/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.common.dtos;


import com.mycompany.persistencia.enums.CategoriaServicio;
import com.mycompany.persistencia.enums.GrupoPedido;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class ServicioDTO {
    private Long id;
    private String nombre;
    private String descripcion;
    private double precio;
    private CategoriaServicio categoria = CategoriaServicio.EXTRA;
    /** Parte del «Pedido de la semana» en la que va. */
    private GrupoPedido grupoPedido;

}
