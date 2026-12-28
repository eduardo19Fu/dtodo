package xyz.pangosoft.dtodo.repository;

import java.util.Collection;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import xyz.pangosoft.dtodo.model.ConteoInventario;
import xyz.pangosoft.dtodo.model.enums.EstadoConteoEnum;
import xyz.pangosoft.dtodo.model.enums.TipoUbicacionConteoEnum;

public interface IConteoInventarioRepository extends JpaRepository<ConteoInventario, Long> {

    @Query("SELECT c FROM ConteoInventario c WHERE c.tipoUbicacion IN :tipos AND (:estado IS NULL OR c.estado = :estado)")
    Page<ConteoInventario> findListado(@Param("tipos") Collection<TipoUbicacionConteoEnum> tipos,
            @Param("estado") EstadoConteoEnum estado, Pageable pageable);

    /**
     * Bloquea el conteo para capturar o cambiar su estado, de modo que no se capture mientras se revisa o aprueba.
     * Es exclusivo también para capturar: el bloqueo compartido genera "for share", que MariaDB no admite.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ConteoInventario c WHERE c.idConteo = :id")
    Optional<ConteoInventario> findParaActualizar(@Param("id") Long id);

    /** Serializa las aperturas de una misma ubicación para que dos conteos no tomen los mismos productos. */
    @Query(value = "SELECT id_sucursal FROM sucursales WHERE id_sucursal = :id FOR UPDATE", nativeQuery = true)
    Integer bloquearSucursal(@Param("id") Integer idSucursal);

    @Query(value = "SELECT id_bodega FROM bodegas WHERE id_bodega = :id FOR UPDATE", nativeQuery = true)
    Integer bloquearBodega(@Param("id") Integer idBodega);
}
