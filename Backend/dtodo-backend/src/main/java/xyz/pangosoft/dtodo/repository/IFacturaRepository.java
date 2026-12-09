package xyz.pangosoft.dtodo.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import xyz.pangosoft.dtodo.dto.FacturaDto;
import xyz.pangosoft.dtodo.dto.DetalleDocumentoDto;
import xyz.pangosoft.dtodo.dto.DocumentoOrigenNotaDto;
import xyz.pangosoft.dtodo.dto.DocumentoRecienteNotaDto;
import xyz.pangosoft.dtodo.model.Factura;
import xyz.pangosoft.dtodo.model.Proforma;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Optional;

public interface IFacturaRepository extends JpaRepository<Factura, Long> {

    @Query("select new xyz.pangosoft.dtodo.dto.ActividadDashboardDto(day(f.fecha), count(f), sum(f.total)) " +
            "from Factura f where f.usuario.idUsuario = :idUsuario and f.fecha >= :desde and f.fecha < :hasta " +
            "and f.estado.estado <> 'ANULADO' group by day(f.fecha) order by day(f.fecha)")
    List<xyz.pangosoft.dtodo.dto.ActividadDashboardDto> actividadDashboard(@Param("idUsuario") Integer idUsuario,
            @Param("desde") Date desde, @Param("hasta") Date hasta);

    @Query(value = "Select get_cant_ventas()", nativeQuery = true)
    Integer getCantidadVentas();

    // Mismo criterio que get_cant_ventas() (excluye facturas anuladas, id_estado = 4), pero
    // acotado a un usuario -- usado por el dashboard para un cobrador que solo debe ver sus propias ventas.
    @Query("select count(f) from Factura f where f.usuario.idUsuario = :idUsuario and f.estado.idEstado <> 4")
    Long getCantidadVentasPorUsuario(@Param("idUsuario") Integer idUsuario);

    List<Factura> findByFechaBetween(Date iniDate, Date endDate);

    /** Todas las facturas emitidas de una proforma, también las anuladas, de la más antigua a la más reciente. */
    List<Factura> findByIdProformaOrigenOrderByIdFactura(Long idProformaOrigen);

    Optional<Factura> findFacturaByNoFactura(Long noFactura);

    /** Nombre del estado ANULADO: una factura anulada ya no cuenta para la proforma, que se puede volver a facturar. */
    String ESTADO_ANULADA = "ANULADO";

    /** Factura vigente (no anulada) de una proforma; vacío si no tiene o si solo tuvo facturas anuladas. */
    Optional<Factura> findFirstByIdProformaOrigenAndEstado_EstadoNot(Long idProformaOrigen, String estado);

    default Optional<Factura> findVigenteByProformaOrigen(Long idProformaOrigen) {
        return findFirstByIdProformaOrigenAndEstado_EstadoNot(idProformaOrigen, ESTADO_ANULADA);
    }

    /**
     * Bloquea la fila de la proforma. Al emitir una factura se toma antes de revisar las vigentes: dos facturas
     * simultáneas de la misma proforma se serializan y la segunda ve la primera.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Proforma p where p.idProforma = :idProforma")
    Optional<Proforma> bloquearProforma(@Param("idProforma") Long idProforma);

    /** Facturas vigentes de la proforma, con lectura bloqueante (ve lo último confirmado, no una vista anterior). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Factura f where f.idProformaOrigen = :idProformaOrigen and f.estado.estado <> 'ANULADO' order by f.idFactura")
    List<Factura> bloquearVigentesDeProforma(@Param("idProformaOrigen") Long idProformaOrigen);

    Optional<Factura> findFacturaByCorrelativoSatAndSerieSat(String correlativoSat, String serieSat);

    /** Las facturas vigentes (no anuladas) de un período, con su usuario y la ruta y vendedor del cliente: la base de la comisión de tienda. */
    @Query("select distinct f from Factura f left join fetch f.usuario left join fetch f.cliente c left join fetch c.ruta r "
            + "left join fetch r.vendedor where f.fecha >= :desde and f.fecha < :hasta and f.estado.estado <> 'ANULADO' order by f.fecha")
    List<Factura> vigentesEntre(@Param("desde") java.util.Date desde, @Param("hasta") java.util.Date hasta);

    @Query("select new xyz.pangosoft.dtodo.dto.DocumentoOrigenNotaDto(" +
            "f.idFactura, c.idCliente, c.nombre, f.correlativoSat, f.serieSat) " +
            "from Factura f join f.cliente c " +
            "where f.correlativoSat = :correlativo and f.serieSat = :serie")
    Optional<DocumentoOrigenNotaDto> findOrigenNotaDto(@Param("correlativo") String correlativo,
                                                        @Param("serie") String serie);

    /** Últimas facturas certificadas y no anuladas del cliente (estado 4 = anulado). */
    @Query("select new xyz.pangosoft.dtodo.dto.DocumentoRecienteNotaDto(" +
            "f.idFactura, f.correlativoSat, f.serieSat, f.fecha, f.total) " +
            "from Factura f " +
            "where f.cliente.idCliente = :idCliente and f.estado.idEstado <> 4 and f.correlativoSat is not null " +
            "order by f.fecha desc, f.idFactura desc")
    List<DocumentoRecienteNotaDto> findRecientesParaNota(@Param("idCliente") Integer idCliente, Pageable pageable);

    @Query(value = "{call sp_get_facturas(:date1, :date2);}", nativeQuery = true)
    List<Factura> findAllFacturas(@Param("date1") Date date1, @Param("date2") Date date2);

    @Query("select new xyz.pangosoft.dtodo.dto.FacturaDto(" +
            "f.idFactura, f.noFactura, f.serie, f.fecha, f.total, e.idEstado, e.estado, " +
            "u.usuario, concat(coalesce(u.primerNombre, ''), ' ', coalesce(u.apellido, '')), " +
            "c.nombre, c.nit, f.certificacionSat) " +
            "from Factura f join f.estado e join f.usuario u join f.cliente c " +
            "where (:idUsuario is null or u.idUsuario = :idUsuario) " +
            "order by f.fecha desc")
    List<FacturaDto> findUltimasListadoDto(@Param("idUsuario") Integer idUsuario, Pageable pageable);

    @Query("select new xyz.pangosoft.dtodo.dto.FacturaDto(" +
            "f.idFactura, f.noFactura, f.serie, f.fecha, f.total, e.idEstado, e.estado, " +
            "u.usuario, concat(coalesce(u.primerNombre, ''), ' ', coalesce(u.apellido, '')), " +
            "c.nombre, c.nit, f.certificacionSat) " +
            "from Factura f join f.estado e join f.usuario u join f.cliente c " +
            "where f.fecha >= :fechaIni and f.fecha < :fechaFin " +
            "and (:idUsuario is null or u.idUsuario = :idUsuario)")
    Page<FacturaDto> findAllListadoDto(@Param("fechaIni") Date fechaIni,
                                               @Param("fechaFin") Date fechaFin,
                                               @Param("idUsuario") Integer idUsuario,
                                               Pageable pageable);

    @Query("select new xyz.pangosoft.dtodo.dto.FacturaDto(" +
            "f.idFactura, f.noFactura, f.serie, f.fecha, f.total, e.idEstado, e.estado, " +
            "u.usuario, concat(coalesce(u.primerNombre, ''), ' ', coalesce(u.apellido, '')), " +
            "c.nombre, c.nit, f.certificacionSat) " +
            "from Factura f join f.estado e join f.usuario u join f.cliente c " +
            "where f.fecha >= :fechaIni and f.fecha < :fechaFin " +
            "and (:idUsuario is null or u.idUsuario = :idUsuario) and (" +
            "lower(c.nombre) like lower(concat('%', :filtro, '%')) or " +
            "lower(c.nit) like lower(concat('%', :filtro, '%')) or " +
            "lower(u.usuario) like lower(concat('%', :filtro, '%')) or " +
            "lower(concat(coalesce(u.primerNombre, ''), ' ', coalesce(u.apellido, ''))) like lower(concat('%', :filtro, '%')) or " +
            "lower(coalesce(f.serie, '')) like lower(concat('%', :filtro, '%')) or " +
            "str(f.noFactura) like concat('%', :filtro, '%'))")
    Page<FacturaDto> searchListadoDto(@Param("fechaIni") Date fechaIni,
                                              @Param("fechaFin") Date fechaFin,
                                              @Param("idUsuario") Integer idUsuario,
                                              @Param("filtro") String filtro,
                                              Pageable pageable);

    @Query(value = "SELECT d.id_detalle AS idDetalle, p.id_producto AS idProducto, " +
            "p.cod_producto AS codigoProducto, p.nombre AS producto, d.cantidad AS cantidad, " +
            "d.sub_total AS subTotal, d.descuento AS descuento, d.sub_total_descuento AS subTotalDescuento " +
            "FROM facturas_detalle d INNER JOIN productos p ON p.id_producto = d.id_producto " +
            "WHERE d.id_factura = :idFactura ORDER BY d.id_detalle",
            countQuery = "SELECT COUNT(*) FROM facturas_detalle WHERE id_factura = :idFactura",
            nativeQuery = true)
    Page<Object[]> findDetalleDto(@Param("idFactura") Long idFactura, Pageable pageable);

    @Query(value = "SELECT id_producto, cantidad, descuento FROM facturas_detalle " +
            "WHERE id_factura = :idFactura ORDER BY id_detalle", nativeQuery = true)
    List<Object[]> findLineasGuardadas(@Param("idFactura") Long idFactura);
}
