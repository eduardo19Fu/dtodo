package xyz.pangosoft.dtodo.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

/** El empaque de un pedido mayorista: ABIERTO mientras bodega cuenta lo que empaca y CERRADO cuando termina. */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@ToString(exclude = { "detalles", "sucursal", "usuarioAbre", "usuarioCierra", "usuarioReabre" })
@Entity
@Table(name = "empaques")
public class Empaque implements Serializable {

    private static final long serialVersionUID = 3320944180127733910L;

    public static final String ABIERTO = "ABIERTO";
    public static final String CERRADO = "CERRADO";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idEmpaque;

    private Long idProforma;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_sucursal")
    private Sucursal sucursal;

    private String estado;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario_abre")
    private Usuario usuarioAbre;

    private LocalDateTime fechaApertura;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario_cierra")
    private Usuario usuarioCierra;

    private LocalDateTime fechaCierre;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario_reabre")
    private Usuario usuarioReabre;

    private LocalDateTime fechaReapertura;

    private String motivoReapertura;

    /** Cuántas cajas se calcula que tendrá el pedido (el N de «Bulto n de N»); se corrige si cambia. */
    private Integer cajasEstimadas;

    @Builder.Default
    @OneToMany(mappedBy = "empaque", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @OrderBy("idEmpaqueDetalle")
    private List<EmpaqueDetalle> detalles = new ArrayList<>();
}
