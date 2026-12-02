package xyz.pangosoft.dtodo.model;

import java.io.Serializable;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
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

/** Constancia de un trimestre de comisión de tienda que el administrador reabrió: quién, cuándo, por qué y lo que se había liquidado. */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@ToString(exclude = { "usuario" })
@Entity
@Table(name = "comisiones_tienda_deshechas")
public class ComisionTiendaDeshecha implements Serializable {

    private static final long serialVersionUID = 1182940466623715844L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idDeshecha;

    private Integer anio;

    private Integer trimestre;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario")
    private Usuario usuario;

    private String motivo;

    @Column(length = 4000)
    private String resumen;

    private LocalDateTime fecha;
}
