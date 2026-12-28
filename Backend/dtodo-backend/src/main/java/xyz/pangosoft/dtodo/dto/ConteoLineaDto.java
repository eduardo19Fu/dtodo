package xyz.pangosoft.dtodo.dto;

import java.time.LocalDateTime;

/** Línea tal como la ve quien cuenta: sin existencia del sistema (conteo ciego). */
public record ConteoLineaDto(Integer idProducto, String codigo, String nombre, Integer cantidadContada,
        LocalDateTime fechaConteo, String contadoPor) {
}
