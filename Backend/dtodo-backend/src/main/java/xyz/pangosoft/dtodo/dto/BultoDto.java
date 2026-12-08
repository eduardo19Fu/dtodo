package xyz.pangosoft.dtodo.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import lombok.Data;
import lombok.NoArgsConstructor;

/** Un bulto con lo que lleva. */
@Data
@NoArgsConstructor
public class BultoDto {

    private Long idBulto;
    private Integer idCliente;
    private String cliente;
    private Integer numero;
    /** El N de «Bulto n de N»: las cajas estimadas del pedido (o las del día, en los bultos anteriores). */
    private int total;
    /** ABIERTO mientras se llena la caja; CERRADO cuando se imprimió su etiqueta. */
    private String estado;
    /** La etiqueta se imprimió con otro N: hay que reimprimirla. */
    private boolean etiquetaDesactualizada;
    private String usuario;
    private LocalDateTime fechaCreacion;
    private List<Linea> lineas = new ArrayList<>();

    @Data
    @NoArgsConstructor
    public static class Linea {
        private Long idEmpaqueDetalle;
        private Long idProforma;
        private String noProforma;
        private String codigo;
        private String producto;
        private Integer cantidad;
    }
}
