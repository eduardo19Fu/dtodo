package xyz.pangosoft.dtodo.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import xyz.pangosoft.dtodo.model.Empaque;

public interface IEmpaqueRepository extends JpaRepository<Empaque, Long> {

    /** El empaque vigente de un pedido (abierto o cerrado); un pedido tiene uno solo. */
    Optional<Empaque> findFirstByIdProformaOrderByIdEmpaqueDesc(Long idProforma);

    /**
     * Lo que no se empacó de los pedidos con empaque cerrado, una fila por línea con faltante: pedido, cliente, ruta, producto, pedido,
     * empacado, motivo y fecha de cierre. Se filtra por cliente y sucursal (ambos opcionales) y por la fecha de cierre.
     */
    @Query("select e.idEmpaque, p.idProforma, p.noProforma, c.idCliente, c.nombre, r.nombre, pr.codProducto, pr.nombre, d.cantidadPedida, "
            + "d.cantidadEmpacada, d.motivoFaltante, d.observacionFaltante, e.fechaCierre, s.nombre "
            + "from Empaque e, EmpaqueDetalle d, Proforma p left join p.cliente c left join p.ruta r left join e.sucursal s, Producto pr "
            + "where d.empaque = e and p.idProforma = e.idProforma and pr = d.producto and e.estado = 'CERRADO' "
            + "and d.cantidadEmpacada < d.cantidadPedida and e.fechaCierre >= :desde and e.fechaCierre < :hasta "
            + "and (:idCliente is null or c.idCliente = :idCliente) and (:idSucursal is null or s.idSucursal = :idSucursal) "
            + "order by e.fechaCierre desc, p.noProforma, pr.nombre")
    List<Object[]> noDespachados(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta,
            @Param("idCliente") Integer idCliente, @Param("idSucursal") Integer idSucursal);
}
