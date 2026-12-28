package xyz.pangosoft.dtodo.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import xyz.pangosoft.dtodo.dto.ConteoDiferenciaDto;
import xyz.pangosoft.dtodo.dto.ConteoLineaDto;
import xyz.pangosoft.dtodo.dto.ConteoResumenDto;
import xyz.pangosoft.dtodo.model.ConteoInventarioDetalle;

public interface IConteoInventarioDetalleRepository extends JpaRepository<ConteoInventarioDetalle, Long> {

    String COINCIDE = " AND (:t1 = '' OR CONCAT(LOWER(p.nombre), ' ', LOWER(COALESCE(p.codProducto, ''))) LIKE CONCAT('%', :t1, '%'))"
            + " AND (:t2 = '' OR CONCAT(LOWER(p.nombre), ' ', LOWER(COALESCE(p.codProducto, ''))) LIKE CONCAT('%', :t2, '%'))"
            + " AND (:t3 = '' OR CONCAT(LOWER(p.nombre), ' ', LOWER(COALESCE(p.codProducto, ''))) LIKE CONCAT('%', :t3, '%'))"
            + " AND (:t4 = '' OR CONCAT(LOWER(p.nombre), ' ', LOWER(COALESCE(p.codProducto, ''))) LIKE CONCAT('%', :t4, '%'))"
            + " AND (:t5 = '' OR CONCAT(LOWER(p.nombre), ' ', LOWER(COALESCE(p.codProducto, ''))) LIKE CONCAT('%', :t5, '%'))"
            + " AND (:t6 = '' OR CONCAT(LOWER(p.nombre), ' ', LOWER(COALESCE(p.codProducto, ''))) LIKE CONCAT('%', :t6, '%'))";

    String VISTA_CAPTURA = " AND (:vista = 'TODAS' OR (:vista = 'PENDIENTES' AND d.cantidadContada IS NULL)"
            + " OR (:vista = 'CONTADAS' AND d.cantidadContada IS NOT NULL))";

    String VISTA_REVISION = " AND (:vista = 'TODAS' OR (:vista = 'FALTANTES' AND d.diferencia < 0)"
            + " OR (:vista = 'SOBRANTES' AND d.diferencia > 0) OR (:vista = 'NO_CONTADOS' AND d.cantidadContada IS NULL))";

    @Query(value = "SELECT new xyz.pangosoft.dtodo.dto.ConteoLineaDto(p.idProducto, p.codProducto, p.nombre, "
            + "d.cantidadContada, d.fechaConteo, u.usuario) FROM ConteoInventarioDetalle d JOIN d.producto p "
            + "LEFT JOIN d.usuarioConteo u WHERE d.conteo.idConteo = :id" + VISTA_CAPTURA + COINCIDE,
            countQuery = "SELECT COUNT(d) FROM ConteoInventarioDetalle d JOIN d.producto p "
                    + "WHERE d.conteo.idConteo = :id" + VISTA_CAPTURA + COINCIDE)
    Page<ConteoLineaDto> findLineas(@Param("id") Long idConteo, @Param("vista") String vista,
            @Param("t1") String t1, @Param("t2") String t2, @Param("t3") String t3, @Param("t4") String t4,
            @Param("t5") String t5, @Param("t6") String t6, Pageable pageable);

    @Query(value = "SELECT new xyz.pangosoft.dtodo.dto.ConteoDiferenciaDto(p.idProducto, p.codProducto, p.nombre, "
            + "d.existenciaCorte, d.existenciaAlContar, d.cantidadContada, d.diferencia, "
            + "COALESCE(d.costoUnitario, p.precioCompra)) FROM ConteoInventarioDetalle d JOIN d.producto p "
            + "WHERE d.conteo.idConteo = :id" + VISTA_REVISION + COINCIDE,
            countQuery = "SELECT COUNT(d) FROM ConteoInventarioDetalle d JOIN d.producto p "
                    + "WHERE d.conteo.idConteo = :id" + VISTA_REVISION + COINCIDE)
    Page<ConteoDiferenciaDto> findDiferencias(@Param("id") Long idConteo, @Param("vista") String vista,
            @Param("t1") String t1, @Param("t2") String t2, @Param("t3") String t3, @Param("t4") String t4,
            @Param("t5") String t5, @Param("t6") String t6, Pageable pageable);

    @Query("SELECT new xyz.pangosoft.dtodo.dto.ConteoResumenDto("
            + "COALESCE(SUM(CASE WHEN d.diferencia < 0 THEN -d.diferencia ELSE 0 END), 0), "
            + "COALESCE(SUM(CASE WHEN d.diferencia < 0 THEN -d.diferencia * COALESCE(d.costoUnitario, p.precioCompra, 0) ELSE 0 END), 0), "
            + "COALESCE(SUM(CASE WHEN d.diferencia > 0 THEN d.diferencia ELSE 0 END), 0), "
            + "COALESCE(SUM(CASE WHEN d.diferencia > 0 THEN d.diferencia * COALESCE(d.costoUnitario, p.precioCompra, 0) ELSE 0 END), 0), "
            + "COALESCE(SUM(CASE WHEN d.cantidadContada IS NULL THEN 1 ELSE 0 END), 0)) "
            + "FROM ConteoInventarioDetalle d JOIN d.producto p WHERE d.conteo.idConteo = :id")
    ConteoResumenDto resumir(@Param("id") Long idConteo);

    long countByConteo_IdConteo(Long idConteo);

    long countByConteo_IdConteoAndCantidadContadaNotNull(Long idConteo);

    Optional<ConteoInventarioDetalle> findByConteo_IdConteoAndProducto_IdProducto(Long idConteo, Integer idProducto);

    /** Líneas contadas, en orden de producto para tomar los bloqueos de inventario siempre igual. */
    @Query("SELECT d FROM ConteoInventarioDetalle d JOIN FETCH d.producto p WHERE d.conteo.idConteo = :id "
            + "AND d.cantidadContada IS NOT NULL ORDER BY p.idProducto")
    List<ConteoInventarioDetalle> findContadas(@Param("id") Long idConteo);

    @Modifying(flushAutomatically = true)
    @Query(value = "INSERT INTO conteos_inventario_detalle (id_conteo, id_producto, existencia_corte, incluido) "
            + "SELECT :idConteo, i.id_producto, i.stock, FALSE FROM inventario_sucursal i "
            + "JOIN productos p ON p.id_producto = i.id_producto WHERE i.id_sucursal = :idUbicacion "
            + "AND (:idTipo IS NULL OR p.id_tipo_producto = :idTipo) AND (:idMarca IS NULL OR p.id_marca_producto = :idMarca) "
            + "AND (:porCodigos = 0 OR p.cod_producto IN (:codigos))", nativeQuery = true)
    int crearLineasDeSucursal(@Param("idConteo") Long idConteo, @Param("idUbicacion") Integer idSucursal,
            @Param("idTipo") Integer idTipo, @Param("idMarca") Integer idMarca, @Param("porCodigos") int porCodigos,
            @Param("codigos") Collection<String> codigos);

    @Modifying(flushAutomatically = true)
    @Query(value = "INSERT INTO conteos_inventario_detalle (id_conteo, id_producto, existencia_corte, incluido) "
            + "SELECT :idConteo, i.id_producto, i.stock, FALSE FROM inventario_bodega i "
            + "JOIN productos p ON p.id_producto = i.id_producto WHERE i.id_bodega = :idUbicacion "
            + "AND (:idTipo IS NULL OR p.id_tipo_producto = :idTipo) AND (:idMarca IS NULL OR p.id_marca_producto = :idMarca) "
            + "AND (:porCodigos = 0 OR p.cod_producto IN (:codigos))", nativeQuery = true)
    int crearLineasDeBodega(@Param("idConteo") Long idConteo, @Param("idUbicacion") Integer idBodega,
            @Param("idTipo") Integer idTipo, @Param("idMarca") Integer idMarca, @Param("porCodigos") int porCodigos,
            @Param("codigos") Collection<String> codigos);

    /** Productos de este conteo que ya están en otro conteo sin cerrar de la misma ubicación. */
    @Query("SELECT COUNT(d) FROM ConteoInventarioDetalle d, ConteoInventarioDetalle o "
            + "WHERE d.conteo.idConteo = :id AND o.producto = d.producto AND o.conteo.idConteo <> :id "
            + "AND o.conteo.estado IN (xyz.pangosoft.dtodo.model.enums.EstadoConteoEnum.ABIERTO, "
            + "xyz.pangosoft.dtodo.model.enums.EstadoConteoEnum.EN_REVISION) "
            + "AND o.conteo.tipoUbicacion = d.conteo.tipoUbicacion "
            + "AND (o.conteo.sucursal.idSucursal = :idUbicacion OR o.conteo.bodega.idBodega = :idUbicacion)")
    long contarTraslapes(@Param("id") Long idConteo, @Param("idUbicacion") Integer idUbicacion);
}
