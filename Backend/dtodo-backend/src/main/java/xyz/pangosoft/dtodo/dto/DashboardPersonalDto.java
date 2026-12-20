package xyz.pangosoft.dtodo.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import lombok.Data;

@Data
public class DashboardPersonalDto {
    private int anio;
    private int mes;
    /** Nulo si el rol no permite consultar facturas. */
    private Resumen ventas;
    private Resumen proformas;

    @Data
    public static class Resumen {
        private long cantidad;
        private BigDecimal total = BigDecimal.ZERO;
        private List<ActividadDashboardDto> actividad = new ArrayList<>();
        private List<Documento> recientes = new ArrayList<>();
    }

    @Data
    public static class Documento {
        private Long id;
        private String numero;
        private Date fecha;
        private String cliente;
        private String estado;
        private BigDecimal total;
    }
}
