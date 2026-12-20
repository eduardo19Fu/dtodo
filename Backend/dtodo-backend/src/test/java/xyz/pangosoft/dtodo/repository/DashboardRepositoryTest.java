package xyz.pangosoft.dtodo.repository;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityManager;
import xyz.pangosoft.dtodo.model.*;

@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@ActiveProfiles("context-test")
@Transactional
class DashboardRepositoryTest {
    @Autowired private IFacturaRepository facturas;
    @Autowired private IProformaRepository proformas;
    @Autowired private IInventarioSucursalRepository inventario;
    @Autowired private EntityManager em;

    private Date fecha(String valor) {
        return Date.from(LocalDate.parse(valor).atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    @Test
    void agregaSoloDocumentosPropiosVigentesDelMesYLosRecientesNoIncluyenOtrosUsuarios() {
        Estado activo = Estado.builder().estado("ACTIVO").build();
        Estado anulado = Estado.builder().estado("ANULADO").build();
        em.persist(activo); em.persist(anulado);
        Usuario ana = Usuario.builder().usuario("anaDashboard").password("x").build();
        Usuario luis = Usuario.builder().usuario("luisDashboard").password("x").build();
        em.persist(ana); em.persist(luis);
        Cliente cliente = Cliente.builder().nombre("Cliente de prueba").build();
        em.persist(cliente);
        for (int i = 0; i < 5; i++) {
            Usuario usuario = i == 3 ? luis : ana;
            Estado estado = i == 2 ? anulado : activo;
            String dia = i == 4 ? "2025-12-01" : "2025-11-02";
            Factura f = new Factura();
            f.setUsuario(usuario); f.setEstado(estado); f.setCliente(cliente);
            f.setTotal(new BigDecimal("10.10")); f.setNoFactura((long) i);
            em.persist(f); f.setFecha(fecha(dia));
            Proforma p = new Proforma();
            p.setUsuario(usuario); p.setEstado(estado); p.setCliente(cliente);
            p.setTotal(new BigDecimal("20.20")); p.setNoProforma("P" + i);
            em.persist(p); p.setFechaEmision(fecha(dia));
        }
        em.flush(); em.clear();
        var ventas = facturas.actividadDashboard(ana.getIdUsuario(), fecha("2025-11-01"), fecha("2025-12-01"));
        assertEquals(1, ventas.size());
        assertEquals(2, ventas.get(0).getDia());
        assertEquals(2L, ventas.get(0).getCantidad());
        assertEquals(0, new BigDecimal("20.20").compareTo(ventas.get(0).getTotal()));
        var cotizaciones = proformas.actividadDashboard(ana.getIdUsuario(), fecha("2025-11-01"), fecha("2025-12-01"));
        assertEquals(2L, cotizaciones.get(0).getCantidad());
        assertEquals(0, new BigDecimal("40.40").compareTo(cotizaciones.get(0).getTotal()));
        var recientes = facturas.findAllListadoDto(fecha("2025-11-01"), fecha("2025-12-01"), ana.getIdUsuario(), PageRequest.of(0, 5));
        assertEquals(3, recientes.getTotalElements()); // Incluye el anulado con su estado visible.
        assertTrue(recientes.stream().allMatch(f -> "anaDashboard".equals(f.getUsuario())));
        var propuestas = proformas.findAllListadoDto(fecha("2025-11-01"), fecha("2025-12-01"), ana.getIdUsuario(), PageRequest.of(0, 5));
        assertEquals(3, propuestas.getTotalElements());
        assertTrue(propuestas.stream().allMatch(p -> "anaDashboard".equals(p.getUsuario())));
    }

    @Test
    void resumenDeExistenciasExcluyeOtrasSucursalesYCuentaAgotadosSeparadosDeBajoMinimo() {
        Sucursal central = Sucursal.builder().nombre("Central dashboard").direccion("Jalapa").codigoEstablecimientoSat(1).build();
        Sucursal otra = Sucursal.builder().nombre("Otra dashboard").direccion("Jalapa").codigoEstablecimientoSat(2).build();
        em.persist(central); em.persist(otra);
        MarcaProducto marca = MarcaProducto.builder().marca("Marca dashboard").build();
        TipoProducto tipo = TipoProducto.builder().tipoProducto("Tipo dashboard").build();
        em.persist(marca); em.persist(tipo);
        for (int i = 0; i < 5; i++) {
            Producto producto = new Producto();
            producto.setCodProducto("DASH-" + i); producto.setNombre("Producto " + i);
            producto.setMarcaProducto(marca); producto.setTipoProducto(tipo);
            em.persist(producto);
            em.persist(InventarioSucursal.builder().producto(producto).sucursal(i == 4 ? otra : central)
                    .stock(i == 0 || i == 4 ? 0 : i * 2).stockMinimo(i == 3 ? null : 5).build());
        }
        em.flush();
        var dto = inventario.resumenDashboard(central.getIdSucursal());
        assertEquals(4L, dto.getProductos());
        assertEquals(1L, dto.getSinExistencia());
        assertEquals(2L, dto.getBajoMinimo());
        assertEquals(0L, inventario.resumenDashboard(-1).getProductos());
    }
}
