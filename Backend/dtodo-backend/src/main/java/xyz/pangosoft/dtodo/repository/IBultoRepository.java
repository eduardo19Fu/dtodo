package xyz.pangosoft.dtodo.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import xyz.pangosoft.dtodo.model.Bulto;

public interface IBultoRepository extends JpaRepository<Bulto, Long> {

    /**
     * Lo empacado que todavía se puede poner en bultos: una fila por línea de empaque cerrado de un pedido que sigue «Empacado», con las
     * unidades que ya van en bultos. Se pide por cliente.
     */
    @Query("select ed, e.idEmpaque, p.idProforma, p.noProforma, "
            + "coalesce((select sum(bd.cantidad) from BultoDetalle bd where bd.empaqueDetalle = ed), 0) "
            + "from Empaque e, EmpaqueDetalle ed, Proforma p "
            + "where ed.empaque = e and p.idProforma = e.idProforma and e.estado = 'CERRADO' and p.estadoPedido = 'EMPACADA' "
            + "and ed.lineaEliminada = false and ed.cantidadEmpacada > 0 and p.cliente.idCliente = :idCliente "
            + "order by p.noProforma, ed.idEmpaqueDetalle")
    List<Object[]> lineasEmpacadas(@Param("idCliente") Integer idCliente);

    /** Los clientes con pedidos empacados: id, nombre y cuántos pedidos tienen empacados. */
    @Query("select c.idCliente, c.nombre, count(distinct p.idProforma) "
            + "from Empaque e, Proforma p join p.cliente c "
            + "where p.idProforma = e.idProforma and e.estado = 'CERRADO' and p.estadoPedido = 'EMPACADA' "
            + "group by c.idCliente, c.nombre order by c.nombre")
    List<Object[]> clientesConEmpacados();

    long countByCliente_IdClienteAndFechaCreacionGreaterThanEqualAndFechaCreacionLessThan(Integer idCliente, LocalDateTime desde,
            LocalDateTime hasta);

    /** Los bultos del cliente de un período (los del día, para la etiqueta «n de total»). */
    List<Bulto> findByCliente_IdClienteAndFechaCreacionGreaterThanEqualAndFechaCreacionLessThanOrderByNumero(Integer idCliente,
            LocalDateTime desde, LocalDateTime hasta);

    /** Los bultos que llevan algo de un empaque (para no reabrirlo con bultos armados). */
    @Query("select count(bd) from BultoDetalle bd where bd.empaqueDetalle.empaque.idEmpaque = :idEmpaque")
    long contarDelEmpaque(@Param("idEmpaque") Long idEmpaque);

    /** Los bultos de un pedido, con el pedido de cada línea (para listarlos en el empaque y en la nota de envío). */
    @Query("select distinct b from Bulto b join b.detalles d where d.empaqueDetalle.empaque.idProforma = :idProforma order by b.fechaCreacion, b.numero")
    List<Bulto> delPedido(@Param("idProforma") Long idProforma);
}
