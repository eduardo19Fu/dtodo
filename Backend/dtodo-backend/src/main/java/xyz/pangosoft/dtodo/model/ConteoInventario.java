package xyz.pangosoft.dtodo.model;

import java.io.Serializable;
import java.time.LocalDateTime;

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
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import xyz.pangosoft.dtodo.model.enums.AlcanceConteoEnum;
import xyz.pangosoft.dtodo.model.enums.EstadoConteoEnum;
import xyz.pangosoft.dtodo.model.enums.TipoUbicacionConteoEnum;

/** Conteo físico de una sucursal o de una bodega. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "conteos_inventario")
public class ConteoInventario implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idConteo;

    @Enumerated(EnumType.STRING)
    private TipoUbicacionConteoEnum tipoUbicacion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_sucursal")
    private Sucursal sucursal;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_bodega")
    private Bodega bodega;

    @Enumerated(EnumType.STRING)
    private EstadoConteoEnum estado;

    @Enumerated(EnumType.STRING)
    private AlcanceConteoEnum alcance;

    private String descripcionAlcance;

    /** Id de la categoría o marca cuando el alcance se limita a una. */
    private Integer idReferenciaAlcance;

    private LocalDateTime fechaCorte;

    /** Fecha en que se aprobó o anuló. */
    private LocalDateTime fechaCierre;

    private String observaciones;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario_abre")
    private Usuario usuarioAbre;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario_cierra")
    private Usuario usuarioCierra;
}
