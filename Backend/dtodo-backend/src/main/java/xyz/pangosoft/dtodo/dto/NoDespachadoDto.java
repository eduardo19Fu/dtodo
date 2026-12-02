package xyz.pangosoft.dtodo.dto;

import java.time.LocalDateTime;

import lombok.Data;
import lombok.NoArgsConstructor;
import xyz.pangosoft.dtodo.model.enums.MotivoFaltanteEnum;

/** Lo que no se pudo despachar de una línea de un pedido al cerrar su empaque. */
@Data
@NoArgsConstructor
public class NoDespachadoDto {
    private Long idEmpaque;
    private Long idProforma;
    private String noProforma;
    private Integer idCliente;
    private String cliente;
    private String ruta;
    private String codigo;
    private String producto;
    private Integer cantidadPedida;
    private Integer cantidadEmpacada;
    private Integer faltante;
    private MotivoFaltanteEnum motivo;
    private String observacion;
    private LocalDateTime fechaCierre;
    private String sucursal;
}
