package xyz.pangosoft.dtodo.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import jakarta.persistence.EntityManager;
import xyz.pangosoft.dtodo.error.exceptions.BadRequestException;
import xyz.pangosoft.dtodo.model.Compra;
import xyz.pangosoft.dtodo.model.CompraDetalle;
import xyz.pangosoft.dtodo.model.Estado;
import xyz.pangosoft.dtodo.model.InventarioSucursal;
import xyz.pangosoft.dtodo.model.MarcaProducto;
import xyz.pangosoft.dtodo.model.Producto;
import xyz.pangosoft.dtodo.model.Proveedor;
import xyz.pangosoft.dtodo.model.Sucursal;
import xyz.pangosoft.dtodo.model.TipoProducto;
import xyz.pangosoft.dtodo.model.Usuario;
import xyz.pangosoft.dtodo.service.ICompraService;
import xyz.pangosoft.dtodo.service.IInventarioSucursalService;

/** Corrección de compras contra H2 con los servicios reales: el inventario debe quedar exacto y sin líneas huérfanas. */
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("context-test")
@Transactional
class CompraEdicionIntegracionTest {

    @Autowired
    private ICompraService compraService;
    @Autowired
    private IInventarioSucursalService inventarioService;
    @Autowired
    private EntityManager em;
    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper mapper;

    private Sucursal central;
    private Usuario usuario;
    private Proveedor proveedor;
    private Producto equivocado;
    private Producto correcto;
    private Long idCompra;

    @BeforeEach
    void escenario() {
        Estado activo = Estado.builder().estado("ACTIVO").build();
        em.persist(activo);
        central = Sucursal.builder().nombre("Central").direccion("Jalapa").codigoEstablecimientoSat(1).esPrincipal(true)
                .estado(activo).build();
        em.persist(central);
        usuario = Usuario.builder().usuario("irene").primerNombre("Irene").apellido("Ortega").password("x").build();
        em.persist(usuario);
        proveedor = new Proveedor();
        proveedor.setNombre("PROVEEDOR");
        proveedor.setEstado(activo);
        em.persist(proveedor);
        MarcaProducto marca = MarcaProducto.builder().marca("MARCA").build();
        TipoProducto tipo = TipoProducto.builder().tipoProducto("TIPO").build();
        em.persist(marca);
        em.persist(tipo);
        equivocado = producto("A-1", marca, tipo);
        correcto = producto("B-2", marca, tipo);

        Compra compra = datos(linea(equivocado, 10));
        compra.setUsuario(usuario);
        compra.setSucursal(central);
        idCompra = compraService.crear(compra).getIdCompra();
        em.flush();
        em.clear();
    }

    private Producto producto(String codigo, MarcaProducto marca, TipoProducto tipo) {
        Producto producto = Producto.builder().codProducto(codigo).nombre(codigo).precioVenta(new BigDecimal("10.00"))
                .precioCompra(new BigDecimal("5.00")).marcaProducto(marca).tipoProducto(tipo).build();
        em.persist(producto);
        em.persist(InventarioSucursal.builder().sucursal(central).producto(producto).stock(0).build());
        return producto;
    }

    private Compra datos(CompraDetalle... lineas) {
        Compra compra = new Compra();
        compra.setProveedor(proveedor);
        compra.setFechaCompra(LocalDate.now());
        compra.setNoComprobante("F-1");
        compra.setItems(new ArrayList<>(List.of(lineas)));
        return compra;
    }

    private CompraDetalle linea(Producto producto, int cantidad) {
        return CompraDetalle.builder().producto(producto).cantidad(cantidad).precioUnitario(new BigDecimal("5.00")).build();
    }

    private int stock(Producto producto) {
        em.flush();
        em.clear();
        return inventarioService.obtenerStock(central.getIdSucursal(), producto.getIdProducto());
    }

    private long lineasGuardadas() {
        return em.createQuery("select count(d) from CompraDetalle d", Long.class).getSingleResult();
    }

    @Test
    void cambiarElProductoEquivocadoMueveElInventarioSinDejarLineasHuerfanas() {
        compraService.actualizar(idCompra, datos(linea(correcto, 10)), usuario.getIdUsuario());

        assertEquals(0, stock(equivocado));
        assertEquals(10, stock(correcto));
        assertEquals(1, lineasGuardadas());
        assertEquals(0, new BigDecimal("50.00").compareTo(compraService.findById(idCompra).getTotal()));
    }

    @Test
    void cambiarSoloLaCantidadMueveSoloLaDiferenciaYLuegoSePuedeAnular() {
        compraService.actualizar(idCompra, datos(linea(equivocado, 9), linea(correcto, 1)), usuario.getIdUsuario());
        assertEquals(9, stock(equivocado));
        assertEquals(1, stock(correcto));

        compraService.anular(idCompra, usuario.getIdUsuario());
        assertEquals(0, stock(equivocado));
        assertEquals(0, stock(correcto));
        assertThrows(BadRequestException.class,
                () -> compraService.actualizar(idCompra, datos(linea(correcto, 1)), usuario.getIdUsuario()));
    }

    @Test
    void noPermiteCorregirSiLasUnidadesYaSalieron() {
        InventarioSucursal inventario = inventarioService.obtenerParaActualizar(
                em.find(Sucursal.class, central.getIdSucursal()), em.find(Producto.class, equivocado.getIdProducto()));
        inventario.setStock(3);
        inventarioService.guardar(inventario);

        assertThrows(BadRequestException.class,
                () -> compraService.actualizar(idCompra, datos(linea(correcto, 10)), usuario.getIdUsuario()));
    }

    /** El navegador devuelve en el PUT el mismo JSON que recibió en el GET: debe poder leerse tal cual. */
    @Test
    void elJsonDelDetalleSePuedeDevolverParaGuardarLaCorreccion() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(
                "irene", "x", AuthorityUtils.createAuthorityList("ROLE_ADMIN")));
        ObjectNode compra = (ObjectNode) mapper.readTree(mvc.perform(get("/api/compras/" + idCompra))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        ((ObjectNode) compra.get("items").get(0)).put("cantidad", 7);

        mvc.perform(put("/api/compras/" + idCompra + "/" + usuario.getIdUsuario())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(compra)))
                .andExpect(status().isOk());

        SecurityContextHolder.clearContext();
        assertEquals(7, stock(equivocado));
        assertEquals(1, lineasGuardadas());
    }
}
