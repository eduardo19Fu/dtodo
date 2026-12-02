package xyz.pangosoft.dtodo.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;
import lombok.NoArgsConstructor;

/** Lo empacado de un cliente que todavía no está en bultos, y los bultos que ya se armaron. */
@Data
@NoArgsConstructor
public class PendienteBultoDto {

    private Integer idCliente;
    private String cliente;
    private List<Linea> lineas = new ArrayList<>();
    private List<BultoDto> bultos = new ArrayList<>();

    @Data
    @NoArgsConstructor
    public static class Linea {
        private Long idEmpaqueDetalle;
        private Long idProforma;
        private String noProforma;
        private String codigo;
        private String producto;
        private Integer empacada;
        private Integer enBultos;
        private Integer pendiente;
    }
}
