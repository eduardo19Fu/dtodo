package xyz.pangosoft.dtodo.dto;

import java.math.BigDecimal;

/** Línea de la revisión; solo para el administrador. */
public record ConteoDiferenciaDto(Integer idProducto, String codigo, String nombre, int existenciaCorte,
        Integer existenciaAlContar, Integer cantidadContada, Integer diferencia, BigDecimal costoUnitario) {
}
