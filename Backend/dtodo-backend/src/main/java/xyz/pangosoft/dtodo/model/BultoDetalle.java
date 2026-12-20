package xyz.pangosoft.dtodo.model;

import java.io.Serializable;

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

/** Las unidades de una línea de empaque que lleva un bulto. */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@ToString(exclude = { "bulto", "empaqueDetalle" })
@Entity
@Table(name = "bultos_detalle")
public class BultoDetalle implements Serializable {

    private static final long serialVersionUID = -3011827464412905533L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idBultoDetalle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_bulto")
    private Bulto bulto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_empaque_detalle")
    private EmpaqueDetalle empaqueDetalle;

    private Integer cantidad;
}
