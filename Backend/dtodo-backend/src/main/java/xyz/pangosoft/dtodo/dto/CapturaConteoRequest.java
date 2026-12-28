package xyz.pangosoft.dtodo.dto;

import lombok.Data;

/** Captura de un producto, identificado por id o por código. */
@Data
public class CapturaConteoRequest {
    private Integer idProducto;
    private String codigo;
    private Integer cantidad;
}
