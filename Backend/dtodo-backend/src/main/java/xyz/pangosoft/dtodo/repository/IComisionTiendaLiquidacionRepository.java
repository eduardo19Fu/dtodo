package xyz.pangosoft.dtodo.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import xyz.pangosoft.dtodo.model.ComisionTiendaLiquidacion;

public interface IComisionTiendaLiquidacionRepository extends JpaRepository<ComisionTiendaLiquidacion, Long> {

    List<ComisionTiendaLiquidacion> findByAnioAndTrimestre(int anio, int trimestre);

    boolean existsByAnioAndTrimestre(int anio, int trimestre);

    void deleteByAnioAndTrimestre(int anio, int trimestre);
}
