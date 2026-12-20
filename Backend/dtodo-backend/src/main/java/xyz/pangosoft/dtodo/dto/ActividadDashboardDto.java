package xyz.pangosoft.dtodo.dto;

import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Data;

/** Agregado diario de documentos del usuario autenticado. */
@Data
@AllArgsConstructor
public class ActividadDashboardDto {
    private Integer dia;
    private Long cantidad;
    private BigDecimal total;
}
