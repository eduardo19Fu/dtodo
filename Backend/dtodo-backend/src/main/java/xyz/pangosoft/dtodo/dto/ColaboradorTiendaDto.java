package xyz.pangosoft.dtodo.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Un usuario y si cobra la comisión por venta en tienda. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ColaboradorTiendaDto {
    private Integer idUsuario;
    private String nombre;
    private String usuario;
    private boolean activo;
}
