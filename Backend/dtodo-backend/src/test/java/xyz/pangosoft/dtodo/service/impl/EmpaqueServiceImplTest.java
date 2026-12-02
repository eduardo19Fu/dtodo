package xyz.pangosoft.dtodo.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import xyz.pangosoft.dtodo.dto.EmpaqueDto;
import xyz.pangosoft.dtodo.dto.GuardarEmpaqueDto;
import xyz.pangosoft.dtodo.error.exceptions.ReglaNegocioException;
import xyz.pangosoft.dtodo.model.Cliente;
import xyz.pangosoft.dtodo.model.DetalleProforma;
import xyz.pangosoft.dtodo.model.Empaque;
import xyz.pangosoft.dtodo.model.EmpaqueDetalle;
import xyz.pangosoft.dtodo.model.InventarioSucursal;
import xyz.pangosoft.dtodo.model.MovimientoProducto;
import xyz.pangosoft.dtodo.model.Producto;
import xyz.pangosoft.dtodo.model.Proforma;
import xyz.pangosoft.dtodo.model.Sucursal;
import xyz.pangosoft.dtodo.model.Usuario;
import xyz.pangosoft.dtodo.model.enums.EstadoPedidoEnum;
import xyz.pangosoft.dtodo.model.enums.MotivoFaltanteEnum;
import xyz.pangosoft.dtodo.model.enums.TipoMovimientoEnum;
import xyz.pangosoft.dtodo.repository.IDetalleProformaRepository;
import xyz.pangosoft.dtodo.repository.IEmpaqueRepository;
import xyz.pangosoft.dtodo.repository.IProformaRepository;
import xyz.pangosoft.dtodo.service.IAmbitoVendedorService;
import xyz.pangosoft.dtodo.service.IInventarioSucursalService;
import xyz.pangosoft.dtodo.service.IMovimientoProductoService;
import xyz.pangosoft.dtodo.service.IPedidoService;
import xyz.pangosoft.dtodo.service.IProformaAuditoriaService;
import xyz.pangosoft.dtodo.service.IProformaMayoristaService;
import xyz.pangosoft.dtodo.service.IUsuarioService;

class EmpaqueServiceImplTest {

    private IEmpaqueRepository empaqueRepository;
    private IDetalleProformaRepository detalleRepository;
    private IProformaRepository proformaRepository;
    private IPedidoService pedidoService;
    private IProformaMayoristaService mayoristaService;
    private IInventarioSucursalService inventarioService;
    private IMovimientoProductoService movimientoService;
    private IProformaAuditoriaService auditoria;
    private EmpaqueServiceImpl service;

    private Proforma pedido;
    private Producto papel;
    private Producto lapiz;
    private Sucursal sucursal;
    private InventarioSucursal inventario;

    @BeforeEach
    void preparar() {
        empaqueRepository = mock(IEmpaqueRepository.class);
        detalleRepository = mock(IDetalleProformaRepository.class);
        proformaRepository = mock(IProformaRepository.class);
        pedidoService = mock(IPedidoService.class);
        mayoristaService = mock(IProformaMayoristaService.class);
        inventarioService = mock(IInventarioSucursalService.class);
        movimientoService = mock(IMovimientoProductoService.class);
        IAmbitoVendedorService ambito = mock(IAmbitoVendedorService.class);
        IUsuarioService usuarioService = mock(IUsuarioService.class);
        auditoria = mock(IProformaAuditoriaService.class);
        service = new EmpaqueServiceImpl(empaqueRepository, mock(xyz.pangosoft.dtodo.repository.IBultoRepository.class), detalleRepository, proformaRepository, pedidoService, mayoristaService,
                inventarioService, movimientoService, ambito, usuarioService, auditoria);

        Usuario bodega = new Usuario();
        bodega.setIdUsuario(5);
        bodega.setPrimerNombre("Bodega");
        when(ambito.idUsuarioActual()).thenReturn(5);
        when(usuarioService.findById(5)).thenReturn(bodega);
        when(auditoria.motivoObligatorio(any(), any())).thenAnswer(i -> i.getArgument(0));

        sucursal = new Sucursal();
        sucursal.setIdSucursal(1);
        sucursal.setNombre("Central");
        papel = producto(1, "Papel china", "0.50");
        lapiz = producto(2, "Lápiz", "2.00");
        inventario = new InventarioSucursal();
        inventario.setStock(1000);
        when(inventarioService.obtenerParaActualizar(any(), any())).thenReturn(inventario);

        pedido = new Proforma();
        pedido.setIdProforma(10L);
        pedido.setNoProforma("10P");
        pedido.setSucursal(sucursal);
        pedido.setEstadoPedido(EstadoPedidoEnum.LISTO_PARA_EMPAQUE);
        pedido.setCliente(new Cliente());
        // 100 de papel con 33 % de fardo (Q0.335) y 10 lápices sin descuento
        pedido.getItemsProforma().add(linea(100L, papel, 100, 33f, "33.50"));
        pedido.getItemsProforma().add(linea(101L, lapiz, 10, 0f, "20.00"));
        pedido.setTotal(new BigDecimal("53.50"));
        when(pedidoService.obtenerPedido(10L)).thenReturn(pedido);
        when(empaqueRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(proformaRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(proformaRepository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
    }

    private static Producto producto(int id, String nombre, String precio) {
        Producto producto = new Producto();
        producto.setIdProducto(id);
        producto.setNombre(nombre);
        producto.setCodProducto("C" + id);
        producto.setPrecioVenta(new BigDecimal(precio));
        return producto;
    }

    private static DetalleProforma linea(long id, Producto producto, int cantidad, float descuento, String importe) {
        return DetalleProforma.builder().idDetalle(id).producto(producto).cantidad(cantidad).descuento(descuento)
                .subTotal(producto.getPrecioVenta().multiply(new BigDecimal(cantidad))).subTotalDescuento(new BigDecimal(importe))
                .precioUnitario(producto.getPrecioVenta()).build();
    }

    private Empaque abierto() {
        Empaque empaque = Empaque.builder().idEmpaque(1L).idProforma(10L).sucursal(sucursal).estado(Empaque.ABIERTO).build();
        long id = 1;
        for (DetalleProforma l : pedido.getItemsProforma()) {
            empaque.getDetalles().add(EmpaqueDetalle.builder().idEmpaqueDetalle(id++).empaque(empaque).idDetalle(l.getIdDetalle())
                    .producto(l.getProducto()).cantidadPedida(l.getCantidad()).build());
        }
        when(empaqueRepository.findById(1L)).thenReturn(Optional.of(empaque));
        return empaque;
    }

    private static GuardarEmpaqueDto cuenta(int papelEmpacado, int lapizEmpacado, MotivoFaltanteEnum motivo) {
        GuardarEmpaqueDto cuenta = new GuardarEmpaqueDto();
        GuardarEmpaqueDto.Linea a = new GuardarEmpaqueDto.Linea();
        a.setIdEmpaqueDetalle(1L);
        a.setCantidadEmpacada(papelEmpacado);
        a.setMotivoFaltante(motivo);
        GuardarEmpaqueDto.Linea b = new GuardarEmpaqueDto.Linea();
        b.setIdEmpaqueDetalle(2L);
        b.setCantidadEmpacada(lapizEmpacado);
        b.setMotivoFaltante(motivo);
        cuenta.getLineas().add(a);
        cuenta.getLineas().add(b);
        return cuenta;
    }

    @Test
    void abrirCreaElEmpaqueConLasLineasDelPedido() {
        when(empaqueRepository.findFirstByIdProformaOrderByIdEmpaqueDesc(10L)).thenReturn(Optional.empty());

        EmpaqueDto dto = service.abrir(10L);

        assertEquals(Empaque.ABIERTO, dto.getEstado());
        assertEquals(2, dto.getLineas().size());
        assertEquals(100, dto.getLineas().get(0).getCantidadPedida());
        assertEquals(0, dto.getLineas().get(0).getCantidadEmpacada());
    }

    @Test
    void soloSePuedeAbrirUnPedidoListoParaEmpaque() {
        pedido.setEstadoPedido(EstadoPedidoEnum.EN_PREPARACION);
        when(empaqueRepository.findFirstByIdProformaOrderByIdEmpaqueDesc(10L)).thenReturn(Optional.empty());

        assertThrows(ReglaNegocioException.class, () -> service.abrir(10L));
    }

    @Test
    void cerrarConTodoEmpacadoDescuentaElInventarioYDejaElPedidoEmpacado() {
        abierto();

        EmpaqueDto dto = service.cerrar(1L, cuenta(100, 10, null));

        assertEquals(Empaque.CERRADO, dto.getEstado());
        ArgumentCaptor<MovimientoProducto> movimientos = ArgumentCaptor.forClass(MovimientoProducto.class);
        verify(movimientoService, org.mockito.Mockito.times(2)).save(movimientos.capture());
        assertTrue(movimientos.getAllValues().stream().allMatch(m -> m.getTipoMovimiento() == TipoMovimientoEnum.EMPAQUE_PEDIDO));
        assertEquals(100, pedido.getItemsProforma().get(0).getCantidadDescontada());
        assertEquals(0, new BigDecimal("53.50").compareTo(pedido.getTotal()));
        verify(pedidoService).cambiarEstado(eq(pedido), eq(EstadoPedidoEnum.EMPACADA), any(), any());
    }

    @Test
    void conFaltanteLaProformaQuedaConLoEmpacadoYConservaElPrecioDeFardo() {
        abierto();

        service.cerrar(1L, cuenta(60, 10, MotivoFaltanteEnum.SIN_EXISTENCIA));

        DetalleProforma papelLinea = pedido.getItemsProforma().get(0);
        assertEquals(60, papelLinea.getCantidad());
        assertEquals(33f, papelLinea.getDescuento());
        assertEquals(0, new BigDecimal("20.10").compareTo(papelLinea.getSubTotalDescuento()));
        assertEquals(0, new BigDecimal("0.335").compareTo(papelLinea.getNuevoPrecioVenta()));
        assertEquals(0, new BigDecimal("40.10").compareTo(pedido.getTotal()));
        verify(mayoristaService).evaluarCredito(pedido);
    }

    @Test
    void unaLineaSinNadaEmpacadaSaleDeLaProforma() {
        Empaque empaque = abierto();

        service.cerrar(1L, cuenta(0, 10, MotivoFaltanteEnum.NO_ENCONTRADO));

        assertEquals(1, pedido.getItemsProforma().size());
        assertEquals(101L, pedido.getItemsProforma().get(0).getIdDetalle());
        assertTrue(empaque.getDetalles().get(0).isLineaEliminada());
        verify(detalleRepository).delete(any(DetalleProforma.class));
        assertEquals(0, new BigDecimal("20.00").compareTo(pedido.getTotal()));
    }

    @Test
    void siFaltaAlgoHayQueDecirPorQue() {
        abierto();

        assertThrows(ReglaNegocioException.class, () -> service.cerrar(1L, cuenta(60, 10, null)));
        verify(movimientoService, never()).save(any());
    }

    @Test
    void elMotivoOtroPideUnaExplicacion() {
        abierto();

        ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
                () -> service.cerrar(1L, cuenta(60, 10, MotivoFaltanteEnum.OTRO)));
        assertTrue(error.getMessage().contains("Explique"));
    }

    @Test
    void noSePuedeEmpacarMasDeLoPedidoNiCerrarSinNada() {
        abierto();

        assertThrows(ReglaNegocioException.class, () -> service.guardar(1L, cuenta(101, 10, null)));
        assertThrows(ReglaNegocioException.class, () -> service.cerrar(1L, cuenta(0, 0, MotivoFaltanteEnum.SIN_EXISTENCIA)));
    }

    @Test
    void sinExistenciasNoSeCierraYNoSeTocaLaProforma() {
        abierto();
        inventario.setStock(50);

        assertThrows(ReglaNegocioException.class, () -> service.cerrar(1L, cuenta(100, 10, null)));

        verify(movimientoService, never()).save(any());
        assertEquals(100, pedido.getItemsProforma().get(0).getCantidad());
    }

    @Test
    void loQueYaEstabaDescontadoNoSeDescuentaDosVeces() {
        abierto();
        pedido.getItemsProforma().get(0).setCantidadDescontada(40);

        service.cerrar(1L, cuenta(100, 10, null));

        assertEquals(100, pedido.getItemsProforma().get(0).getCantidadDescontada());
        ArgumentCaptor<MovimientoProducto> movimientos = ArgumentCaptor.forClass(MovimientoProducto.class);
        verify(movimientoService, org.mockito.Mockito.times(2)).save(movimientos.capture());
        assertEquals(60, movimientos.getAllValues().get(0).getCantidad());
    }

    @Test
    void unPedidoConEntregasNoSeEmpaca() {
        abierto();
        pedido.getItemsProforma().get(0).setCantidadEntregada(5);

        assertThrows(ReglaNegocioException.class, () -> service.cerrar(1L, cuenta(100, 10, null)));
    }

    @Test
    void reabrirDevuelveElInventarioYRestauraLaProformaIncluidaLaLineaQueSalio() {
        Empaque empaque = abierto();
        service.cerrar(1L, cuenta(0, 10, MotivoFaltanteEnum.NO_ENCONTRADO));
        pedido.setEstadoPedido(EstadoPedidoEnum.EMPACADA);

        service.reabrir(1L, "Se encontró el producto");

        assertEquals(Empaque.ABIERTO, empaque.getEstado());
        assertEquals(2, pedido.getItemsProforma().size());
        DetalleProforma restaurada = pedido.getItemsProforma().get(1);
        assertEquals(100, restaurada.getCantidad());
        assertEquals(0, new BigDecimal("33.50").compareTo(restaurada.getSubTotalDescuento()));
        assertEquals(0, new BigDecimal("53.50").compareTo(pedido.getTotal()));
        assertEquals(0, pedido.getItemsProforma().get(0).getCantidadDescontada());
        assertFalse(empaque.getDetalles().get(0).isLineaEliminada());
        verify(movimientoService).save(org.mockito.ArgumentMatchers.argThat(
                m -> m.getTipoMovimiento() == TipoMovimientoEnum.ANULACION_EMPAQUE_PEDIDO && m.getCantidad() == 10));
        verify(pedidoService).cambiarEstado(eq(pedido), eq(EstadoPedidoEnum.LISTO_PARA_EMPAQUE), any(), any());
    }

    @Test
    void reabrirExigeQueElPedidoSigaEmpacado() {
        Empaque empaque = abierto();
        empaque.setEstado(Empaque.CERRADO);
        pedido.setEstadoPedido(EstadoPedidoEnum.EN_RUTA);

        assertThrows(ReglaNegocioException.class, () -> service.reabrir(1L, "x"));
    }

    @Test
    void unEmpaqueCerradoNoSeEditaSinReabrirlo() {
        Empaque empaque = abierto();
        empaque.setEstado(Empaque.CERRADO);

        assertThrows(ReglaNegocioException.class, () -> service.guardar(1L, cuenta(10, 10, MotivoFaltanteEnum.OTRO)));
    }

    @Test
    void sinHaberAbiertoNadaNoHayEmpaqueDelPedido() {
        when(empaqueRepository.findFirstByIdProformaOrderByIdEmpaqueDesc(10L)).thenReturn(Optional.empty());

        assertEquals(null, service.delPedido(10L));
        assertEquals(new ArrayList<>(), service.noDespachados(null, null, null, null));
    }
}
