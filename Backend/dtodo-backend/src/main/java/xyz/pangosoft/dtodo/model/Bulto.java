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

/** Un bulto (caja) con lo empacado de uno o varios pedidos de un mismo cliente. */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@ToString(exclude = { "detalles", "cliente", "sucursal", "usuario", "empaque" })
@Entity
@Table(name = "bultos")
public class Bulto implements Serializable {

    private static final long serialVersionUID = 5721045539148807012L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idBulto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_cliente")
    private Cliente cliente;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_sucursal")
    private Sucursal sucursal;

    /** El empaque del que sale el bulto; nulo en los bultos armados con la pantalla anterior (por cliente). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_empaque")
    private Empaque empaque;

    public static final String ABIERTO = "ABIERTO";
    public static final String CERRADO = "CERRADO";

    /** ABIERTO mientras se llena la caja; CERRADO cuando se imprime su etiqueta. */
    @Builder.Default
    private String estado = CERRADO;

    /** El N con que se imprimió la etiqueta, para avisar si hay que reimprimirla. */
    private Integer totalEtiqueta;

    /** El número del bulto en su empaque (o en el día para ese cliente, en los bultos anteriores). */
    private Integer numero;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario")
    private Usuario usuario;

    private LocalDateTime fechaCreacion;

    @Builder.Default
    @OneToMany(mappedBy = "bulto", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("idBultoDetalle")
    private List<BultoDetalle> detalles = new ArrayList<>();
}
