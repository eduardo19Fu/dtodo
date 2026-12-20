package xyz.pangosoft.dtodo.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import xyz.pangosoft.dtodo.model.ComisionTiendaConfig;

public interface IComisionTiendaConfigRepository extends JpaRepository<ComisionTiendaConfig, Integer> {

    Optional<ComisionTiendaConfig> findFirstByOrderByFechaDescIdConfigDesc();

    List<ComisionTiendaConfig> findAllByOrderByFechaDescIdConfigDesc();
}
