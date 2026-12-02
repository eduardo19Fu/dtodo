package xyz.pangosoft.dtodo.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;
import lombok.NoArgsConstructor;
import xyz.pangosoft.dtodo.model.enums.MotivoFaltanteEnum;

/** Lo que bodega cuenta en un empaque: la cantidad empacada de cada línea y, si falta, el motivo. */
@Data
@NoArgsConstructor
public class GuardarEmpaqueDto {

    private List<Linea> lineas = new ArrayList<>();

    @Data
    @NoArgsConstructor
    public static class Linea {
        private Long idEmpaqueDetalle;
        private Integer cantidadEmpacada;
        private MotivoFaltanteEnum motivoFaltante;
        private String observacionFaltante;
    }
}
