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
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

/** Lo que se liquidó a un beneficiario en un trimestre. Una vez guardado no se recalcula. */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@ToString(exclude = { "beneficiario", "usuario" })
@Entity
@Table(name = "comisiones_tienda_liquidaciones")
public class ComisionTiendaLiquidacion implements Serializable {

    private static final long serialVersionUID = 6290144770112375527L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idLiquidacion;

    private Integer anio;

    private Integer trimestre;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_beneficiario")
    private Usuario beneficiario;

    /** COLABORADOR o VENDEDOR_RUTA. */
    private String rol;

    private BigDecimal facturado;

    private BigDecimal notasCredito;

    private BigDecimal base;

    private BigDecimal porcentaje;

    private BigDecimal comision;

    /** Quien liquidó. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario")
    private Usuario usuario;

    private LocalDateTime fecha;
}
