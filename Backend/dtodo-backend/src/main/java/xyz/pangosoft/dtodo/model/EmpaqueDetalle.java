package xyz.pangosoft.dtodo.model;

import java.io.Serializable;
import java.math.BigDecimal;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import xyz.pangosoft.dtodo.model.enums.MotivoFaltanteEnum;
import xyz.pangosoft.dtodo.model.enums.TipoDescuentoEnum;

/**
 * Una línea del empaque: lo pedido, lo empacado y el motivo del faltante, más una copia de la línea de la proforma tal como estaba
 * al cerrar el empaque, para poder restaurarla si se reabre (una línea sin nada empacado sale de la proforma).
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@ToString(exclude = { "empaque", "producto" })
@Entity
@Table(name = "empaques_detalle")
public class EmpaqueDetalle implements Serializable {

    private static final long serialVersionUID = -2095117433210587401L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idEmpaqueDetalle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_empaque")
    private Empaque empaque;

    /** La línea de la proforma; sin llave foránea porque la línea puede salir de la proforma al cerrar el empaque. */
    private Long idDetalle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_producto")
    private Producto producto;

    private Integer cantidadPedida;

    @Builder.Default
    private Integer cantidadEmpacada = 0;

    /** Lo que este empaque sacó del inventario; se devuelve si el empaque se reabre. */
    @Builder.Default
    private Integer cantidadDescontada = 0;

    @Enumerated(EnumType.STRING)
    private MotivoFaltanteEnum motivoFaltante;

    private String observacionFaltante;

    /** La línea salió de la proforma porque no se empacó nada de ella. */
    private boolean lineaEliminada;

    // ---- copia de la línea de la proforma al cerrar el empaque
    private Float descuento;
    private BigDecimal nuevoPrecioVenta;
    private BigDecimal subTotal;
    private BigDecimal subTotalDescuento;
    private BigDecimal precioUnitario;

    @Enumerated(EnumType.STRING)
    private TipoDescuentoEnum tipoDescuento;

    private BigDecimal porcentajeSugerido;

    private String observacionLinea;
}
