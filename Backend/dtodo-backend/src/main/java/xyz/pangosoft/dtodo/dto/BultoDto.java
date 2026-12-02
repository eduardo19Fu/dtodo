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
    /** Cuántos bultos tiene el cliente en el día (para «Bulto 2 de 5»). */
    private int totalDelDia;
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
