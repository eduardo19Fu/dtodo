package xyz.pangosoft.dtodo.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Línea de un conteo: un producto, lo que el sistema tenía y lo que se contó. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "conteos_inventario_detalle")
public class ConteoInventarioDetalle implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idDetalle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_conteo")
    private ConteoInventario conteo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_producto")
    private Producto producto;

    private int existenciaCorte;

    /** Nula mientras el producto no se cuenta; no equivale a cero. */
    private Integer cantidadContada;

    private Integer existenciaAlContar;

    private LocalDateTime fechaConteo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario_conteo")
    private Usuario usuarioConteo;

    private Integer diferencia;

    private BigDecimal costoUnitario;

    /** Verdadero si su diferencia se aplicó al inventario. */
    private boolean incluido;
}
