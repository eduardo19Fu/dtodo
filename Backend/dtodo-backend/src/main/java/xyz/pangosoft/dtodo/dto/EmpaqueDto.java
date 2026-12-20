package xyz.pangosoft.dtodo.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import lombok.Data;
import lombok.NoArgsConstructor;
import xyz.pangosoft.dtodo.model.enums.EstadoPedidoEnum;
import xyz.pangosoft.dtodo.model.enums.MotivoFaltanteEnum;
import xyz.pangosoft.dtodo.model.enums.ModalidadEntregaEnum;

/** Un empaque con los datos del pedido y sus líneas. */
@Data
@NoArgsConstructor
public class EmpaqueDto {

    private Long idEmpaque;
    private Long idProforma;
    private String noProforma;
    private Integer idCliente;
    private String cliente;
    private String ruta;
    private ModalidadEntregaEnum modalidadEntrega;
    private EstadoPedidoEnum estadoPedido;
    /** ABIERTO o CERRADO. */
    private String estado;
    private String sucursal;
    private BigDecimal totalPedido;
    private String usuarioAbre;
    private LocalDateTime fechaApertura;
    private String usuarioCierra;
    private LocalDateTime fechaCierre;
    private String motivoReapertura;
    /** Cuántas cajas se calcula que tendrá el pedido. */
    private Integer cajasEstimadas;
    /** Los bultos del empaque (abierto y cerrados), en orden. */
    private List<BultoDto> bultos = new ArrayList<>();
    /** El bulto que acaba de cerrar la última operación, para imprimir su etiqueta. */
    private Long bultoCerrado;
    private List<Linea> lineas = new ArrayList<>();

    @Data
    @NoArgsConstructor
    public static class Linea {
        private Long idEmpaqueDetalle;
        private Long idDetalle;
        private Integer idProducto;
        private String codigo;
        private String producto;
        private Integer cantidadPedida;
        private Integer cantidadEmpacada;
        private MotivoFaltanteEnum motivoFaltante;
        private String observacionFaltante;
        /** La línea salió de la proforma porque no se empacó nada. */
        private boolean lineaEliminada;
        /** Nota de la línea de la proforma (por ejemplo, el desglose de colores). */
        private String observacion;
        /** Existencia actual del producto en la sucursal del empaque; solo se informa mientras el empaque está abierto. */
        private Integer existenciaSucursal;
    }
}
