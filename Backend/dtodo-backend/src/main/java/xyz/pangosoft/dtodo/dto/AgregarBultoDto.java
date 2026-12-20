package xyz.pangosoft.dtodo.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

/** Unidades de una línea del empaque que se ponen en el bulto abierto (o, al corregir, que debe llevar un bulto). */
@Data
@NoArgsConstructor
public class AgregarBultoDto {
    private Long idEmpaqueDetalle;
    private Integer cantidad;
}
