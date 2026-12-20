package xyz.pangosoft.dtodo.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import xyz.pangosoft.dtodo.model.Bulto;

public interface IBultoRepository extends JpaRepository<Bulto, Long> {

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

    /** Los bultos de un empaque en orden. */
    List<Bulto> findByEmpaque_IdEmpaqueOrderByNumero(Long idEmpaque);

    /** Los bultos de los pedidos empacados de un cliente (los que todavía no salen a ruta), para repasarlos y reimprimir sus etiquetas. */
    @Query("select b from Bulto b where b.cliente.idCliente = :idCliente and b.empaque is not null and b.estado = 'CERRADO' "
            + "and exists (select 1 from Proforma p where p.idProforma = b.empaque.idProforma and p.estadoPedido = 'EMPACADA') "
            + "order by b.fechaCreacion, b.numero")
    List<Bulto> delClienteEmpacado(@Param("idCliente") Integer idCliente);

    /** Los bultos de un pedido, con el pedido de cada línea (para listarlos en el empaque y en la nota de envío). */
    @Query("select distinct b from Bulto b join b.detalles d where d.empaqueDetalle.empaque.idProforma = :idProforma order by b.fechaCreacion, b.numero")
    List<Bulto> delPedido(@Param("idProforma") Long idProforma);
}
