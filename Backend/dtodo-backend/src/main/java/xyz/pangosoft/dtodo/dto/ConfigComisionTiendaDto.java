package xyz.pangosoft.dtodo.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** El porcentaje vigente de la comisión por venta en tienda y el historial de sus cambios. */
@Data
@NoArgsConstructor
public class ConfigComisionTiendaDto {

    private BigDecimal porcentaje = BigDecimal.ZERO;
    private List<Cambio> historial = new ArrayList<>();

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Cambio {
        private BigDecimal porcentaje;
        private String usuario;
        private String motivo;
        private LocalDateTime fecha;
    }
}
