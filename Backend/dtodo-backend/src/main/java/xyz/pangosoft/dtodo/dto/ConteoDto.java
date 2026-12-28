package xyz.pangosoft.dtodo.dto;

import java.time.LocalDateTime;

import xyz.pangosoft.dtodo.model.enums.AlcanceConteoEnum;
import xyz.pangosoft.dtodo.model.enums.EstadoConteoEnum;
import xyz.pangosoft.dtodo.model.enums.TipoUbicacionConteoEnum;

/** Encabezado de un conteo; no lleva existencias ni costos porque también lo ve quien cuenta. */
public record ConteoDto(Long idConteo, TipoUbicacionConteoEnum tipoUbicacion, String ubicacion,
        EstadoConteoEnum estado, AlcanceConteoEnum alcance, String descripcionAlcance, LocalDateTime fechaCorte,
        LocalDateTime fechaCierre, String usuarioAbre, String usuarioCierra, String observaciones,
        long totalLineas, long lineasContadas) {
}
