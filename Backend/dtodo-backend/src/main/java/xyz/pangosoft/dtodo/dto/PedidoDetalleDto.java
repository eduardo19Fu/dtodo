package xyz.pangosoft.dtodo.dto;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import lombok.Data;
import lombok.NoArgsConstructor;
import xyz.pangosoft.dtodo.model.enums.CondicionPagoEnum;
import xyz.pangosoft.dtodo.model.enums.EstadoAutorizacionEnum;
import xyz.pangosoft.dtodo.model.enums.EstadoPedidoEnum;
import xyz.pangosoft.dtodo.model.enums.ModalidadEntregaEnum;

/** Un pedido con sus líneas y sus etapas. Sin precios ni costos. */
@Data
@NoArgsConstructor
public class PedidoDetalleDto {

    private Long idProforma;
    private String noProforma;
    private Date fechaEmision;
    private LocalDate fechaEntregaEstimada;
    private String cliente;
    private String negocio;
    private String direccion;
    private String contacto;
    private String telefonoContacto;
    private String ruta;
    private String vendedor;
    private EstadoPedidoEnum estadoPedido;
    /** Cómo recibe el cliente el pedido y, si es transporte ajeno, cuál. */
    private ModalidadEntregaEnum modalidadEntrega;
    private String transporte;
    private EstadoAutorizacionEnum estadoAutorizacion;
    private CondicionPagoEnum condicionPago;
    private EstadoAutorizacionEnum creditoAutorizacion;
    private java.math.BigDecimal excesoCredito;
    private Integer diasCredito;
    private Integer idRepartidor;
    private String repartidor;
    /** Observación general del pedido (cómo se empaca). */
    private String observaciones;
    /** Sucursal de la proforma: la que se propone para descontar el inventario en la entrega. */
    private Integer idSucursal;
    private String sucursal;
    private List<Linea> lineas = new ArrayList<>();
    private List<PedidoEtapaDto> etapas = new ArrayList<>();
    private List<EntregaDto> entregas = new ArrayList<>();
    /** El pedido tiene su empaque cerrado: se entrega tal como se empacó (las cantidades no se editan ni hay inventario que descontar a mano). */
    private boolean conEmpaque;
    /** Los bultos (cajas) del empaque, para controlarlos al entregar. */
    private List<Bulto> bultos = new ArrayList<>();

    @Data
    @NoArgsConstructor
    public static class Bulto {
        private Integer numero;
        /** El N de «Bulto n de N». */
        private Integer total;
        private Integer unidades;
        /** Lo que lleva la caja: «6 × Papel china». */
        private List<String> contenido = new ArrayList<>();
    }

    @Data
    @NoArgsConstructor
    public static class Linea {
        private Long idDetalle;
        private String codigo;
        private String producto;
        private Integer cantidad;
        private String observacion;
        private Integer cantidadEntregada;
        /** Lo que falta por entregar. */
        private Integer pendiente;
    }
}
