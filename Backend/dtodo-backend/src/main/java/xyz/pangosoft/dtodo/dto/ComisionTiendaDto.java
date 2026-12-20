package xyz.pangosoft.dtodo.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import lombok.Data;
import lombok.NoArgsConstructor;

/** Comisión por venta en tienda de un trimestre: lo que gana cada colaborador y cada vendedor de ruta, y las facturas que lo explican. */
@Data
@NoArgsConstructor
public class ComisionTiendaDto {

    private int anio;
    private int trimestre;
    private LocalDate desde;
    /** Último día del trimestre. */
    private LocalDate hasta;
    private BigDecimal porcentaje = BigDecimal.ZERO;
    private boolean trimestreTerminado;
    private boolean liquidado;
    private LocalDateTime fechaLiquidacion;
    private String liquidadoPor;
    private List<Fila> filas = new ArrayList<>();
    private List<Detalle> detalle = new ArrayList<>();
    private BigDecimal totalFacturado = BigDecimal.ZERO;
    private BigDecimal totalNotasCredito = BigDecimal.ZERO;
    private BigDecimal totalComision = BigDecimal.ZERO;

    /** Un beneficiario (colaborador o vendedor de ruta) con lo que suma en el trimestre. */
    @Data
    @NoArgsConstructor
    public static class Fila {
        private Integer idUsuario;
        private String nombre;
        /** COLABORADOR o VENDEDOR_RUTA. */
        private String rol;
        private BigDecimal facturado = BigDecimal.ZERO;
        private BigDecimal notasCredito = BigDecimal.ZERO;
        /** Facturado menos notas de crédito. */
        private BigDecimal base = BigDecimal.ZERO;
        private BigDecimal comision = BigDecimal.ZERO;
        private int documentos;
    }

    /** Una factura (suma) o una nota de crédito (resta) que cuenta para un beneficiario. */
    @Data
    @NoArgsConstructor
    public static class Detalle {
        private Integer idUsuario;
        private String beneficiario;
        private String rol;
        /** FACTURA o NOTA_CREDITO. */
        private String tipo;
        private String documento;
        private LocalDate fecha;
        private String cliente;
        /** Positivo en una factura, negativo en una nota de crédito. */
        private BigDecimal monto = BigDecimal.ZERO;
        private BigDecimal comision = BigDecimal.ZERO;
    }
}
