package xyz.pangosoft.dtodo.dto;

import java.math.BigDecimal;

public record ConteoResumenDto(long faltanteUnidades, BigDecimal faltanteCosto, long sobranteUnidades,
        BigDecimal sobranteCosto, long noContados) {
}
