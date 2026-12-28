package xyz.pangosoft.dtodo.dto;

import java.util.List;

import lombok.Data;

import xyz.pangosoft.dtodo.model.enums.AlcanceConteoEnum;
import xyz.pangosoft.dtodo.model.enums.TipoUbicacionConteoEnum;

@Data
public class AbrirConteoRequest {
    private TipoUbicacionConteoEnum tipoUbicacion;
    /** Id de la sucursal o de la bodega, según el tipo de ubicación. */
    private Integer idUbicacion;
    private AlcanceConteoEnum alcance;
    /** Id de la categoría o marca. */
    private Integer idReferencia;
    /** Códigos de producto cuando el alcance es una lista. */
    private List<String> codigos;
    private String observaciones;
}
