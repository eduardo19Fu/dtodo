package xyz.pangosoft.dtodo.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;
import lombok.NoArgsConstructor;

/** Lo que se pone en un bulto nuevo: unidades de líneas de empaque. */
@Data
@NoArgsConstructor
public class CrearBultoDto {

    private List<Linea> lineas = new ArrayList<>();

    @Data
    @NoArgsConstructor
    public static class Linea {
        private Long idEmpaqueDetalle;
        private Integer cantidad;
    }
}
