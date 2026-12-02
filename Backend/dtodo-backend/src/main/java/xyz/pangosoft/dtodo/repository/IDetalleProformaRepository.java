package xyz.pangosoft.dtodo.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import xyz.pangosoft.dtodo.model.DetalleProforma;

public interface IDetalleProformaRepository extends JpaRepository<DetalleProforma, Long> {
}
