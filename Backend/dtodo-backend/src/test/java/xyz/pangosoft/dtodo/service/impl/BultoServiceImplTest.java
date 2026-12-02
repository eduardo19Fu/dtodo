package xyz.pangosoft.dtodo.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import xyz.pangosoft.dtodo.dto.BultoDto;
import xyz.pangosoft.dtodo.dto.CrearBultoDto;
import xyz.pangosoft.dtodo.dto.PendienteBultoDto;
import xyz.pangosoft.dtodo.error.exceptions.ReglaNegocioException;
import xyz.pangosoft.dtodo.model.Bulto;
import xyz.pangosoft.dtodo.model.BultoDetalle;
import xyz.pangosoft.dtodo.model.Cliente;
import xyz.pangosoft.dtodo.model.Empaque;
import xyz.pangosoft.dtodo.model.EmpaqueDetalle;
import xyz.pangosoft.dtodo.model.Producto;
import xyz.pangosoft.dtodo.model.Proforma;
import xyz.pangosoft.dtodo.model.Ruta;
import xyz.pangosoft.dtodo.model.Sucursal;
import xyz.pangosoft.dtodo.model.Usuario;
import xyz.pangosoft.dtodo.model.enums.EstadoPedidoEnum;
import xyz.pangosoft.dtodo.repository.IBultoRepository;
import xyz.pangosoft.dtodo.repository.IProformaRepository;
import xyz.pangosoft.dtodo.service.IAmbitoVendedorService;
import xyz.pangosoft.dtodo.service.IUsuarioService;

class BultoServiceImplTest {

    private IBultoRepository bultoRepository;
    private IProformaRepository proformaRepository;
    private BultoServiceImpl service;
    private Cliente cliente;
    private EmpaqueDetalle papel;
    private EmpaqueDetalle lapiz;

    @BeforeEach
    void preparar() {
        bultoRepository = mock(IBultoRepository.class);
        proformaRepository = mock(IProformaRepository.class);
        IAmbitoVendedorService ambito = mock(IAmbitoVendedorService.class);
        IUsuarioService usuarioService = mock(IUsuarioService.class);
        service = new BultoServiceImpl(bultoRepository, proformaRepository, ambito, usuarioService);
        Usuario bodega = new Usuario();
        bodega.setIdUsuario(5);
        bodega.setPrimerNombre("Bodega");
        when(ambito.idUsuarioActual()).thenReturn(5);
        when(usuarioService.findById(5)).thenReturn(bodega);

        Ruta ruta = new Ruta();
        ruta.setNombre("Ruta 1");
        cliente = new Cliente();
        cliente.setIdCliente(7);
        cliente.setNombre("Cliente de prueba");
        cliente.setRuta(ruta);
        Sucursal sucursal = new Sucursal();
        sucursal.setNombre("Central");
        Empaque e1 = Empaque.builder().idEmpaque(1L).idProforma(10L).sucursal(sucursal).estado(Empaque.CERRADO).build();
        Empaque e2 = Empaque.builder().idEmpaque(2L).idProforma(11L).sucursal(sucursal).estado(Empaque.CERRADO).build();
        papel = detalle(100L, e1, 1, "Papel china", 10);
        lapiz = detalle(101L, e2, 2, "Lápiz", 4);
        when(bultoRepository.lineasEmpacadas(7)).thenReturn(List.of(
                new Object[] { papel, 1L, 10L, "10P", 0L }, new Object[] { lapiz, 2L, 11L, "11P", 1L }));
        when(bultoRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(bultoRepository.countByCliente_IdClienteAndFechaCreacionGreaterThanEqualAndFechaCreacionLessThan(anyInt(), any(), any()))
                .thenReturn(2L);
        Proforma pedido = new Proforma();
        pedido.setIdProforma(10L);
        pedido.setNoProforma("10P");
        pedido.setCliente(cliente);
        pedido.setEstadoPedido(EstadoPedidoEnum.EMPACADA);
        when(proformaRepository.findById(10L)).thenReturn(Optional.of(pedido));
        Proforma otro = new Proforma();
        otro.setIdProforma(11L);
        otro.setNoProforma("11P");
        otro.setCliente(cliente);
        otro.setEstadoPedido(EstadoPedidoEnum.EMPACADA);
        when(proformaRepository.findById(11L)).thenReturn(Optional.of(otro));
    }

    private static EmpaqueDetalle detalle(long id, Empaque empaque, int idProducto, String nombre, int empacada) {
        Producto producto = new Producto();
        producto.setIdProducto(idProducto);
        producto.setNombre(nombre);
        producto.setCodProducto("C" + idProducto);
        return EmpaqueDetalle.builder().idEmpaqueDetalle(id).empaque(empaque).producto(producto).cantidadPedida(empacada)
                .cantidadEmpacada(empacada).build();
    }

    private static CrearBultoDto bulto(Object... pares) {
        CrearBultoDto dto = new CrearBultoDto();
        for (int i = 0; i < pares.length; i += 2) {
            CrearBultoDto.Linea linea = new CrearBultoDto.Linea();
            linea.setIdEmpaqueDetalle((Long) pares[i]);
            linea.setCantidad((Integer) pares[i + 1]);
            dto.getLineas().add(linea);
        }
        return dto;
    }

    @Test
    void unBultoPuedeMezclarPedidosDelMismoClienteYTomaElNumeroDelDia() {
        BultoDto dto = service.crear(7, bulto(100L, 6, 101L, 3));

        assertEquals(3, dto.getNumero());
        assertEquals(2, dto.getLineas().size());
        assertEquals("10P", dto.getLineas().get(0).getNoProforma());
        assertEquals("11P", dto.getLineas().get(1).getNoProforma());
    }

    @Test
    void noSePuedeTenerMasUnidadesEnBultosQueLasEmpacadas() {
        // del lápiz se empacaron 4 y 1 ya va en un bulto: quedan 3
        assertThrows(ReglaNegocioException.class, () -> service.crear(7, bulto(101L, 4)));
        verify(bultoRepository, never()).save(any());
    }

    @Test
    void unaLineaDeOtroClienteOSinCantidadSeRechaza() {
        assertThrows(ReglaNegocioException.class, () -> service.crear(7, bulto(999L, 1)));
        assertThrows(ReglaNegocioException.class, () -> service.crear(7, bulto(100L, 0)));
        assertThrows(ReglaNegocioException.class, () -> service.crear(7, new CrearBultoDto()));
    }

    @Test
    void lasLineasPendientesDescuentanLoQueYaVaEnBultos() {
        when(bultoRepository.findByCliente_IdClienteAndFechaCreacionGreaterThanEqualAndFechaCreacionLessThanOrderByNumero(anyInt(), any(), any()))
                .thenReturn(new ArrayList<>());
        when(bultoRepository.clientesConEmpacados()).thenReturn(Collections.singletonList(new Object[] { 7, "Cliente de prueba", 2L }));

        PendienteBultoDto pendiente = service.delCliente(7);

        assertEquals(10, pendiente.getLineas().get(0).getPendiente());
        assertEquals(3, pendiente.getLineas().get(1).getPendiente());
        assertEquals("Cliente de prueba", pendiente.getCliente());
    }

    @Test
    void unBultoDeUnPedidoQueYaSalioARutaNoSeDeshace() {
        Bulto armado = Bulto.builder().idBulto(1L).cliente(cliente).numero(1).fechaCreacion(LocalDateTime.now()).build();
        armado.getDetalles().add(BultoDetalle.builder().bulto(armado).empaqueDetalle(papel).cantidad(2).build());
        when(bultoRepository.findById(1L)).thenReturn(Optional.of(armado));
        proformaRepository.findById(10L).get().setEstadoPedido(EstadoPedidoEnum.EN_RUTA);

        assertThrows(ReglaNegocioException.class, () -> service.eliminar(1L));
        verify(bultoRepository, never()).delete(any());

        proformaRepository.findById(10L).get().setEstadoPedido(EstadoPedidoEnum.EMPACADA);
        service.eliminar(1L);
        verify(bultoRepository).delete(armado);
    }

    @Test
    void laEtiquetaEsUnPdfConElClienteElBultoYElTotalDelDia() {
        Bulto armado = Bulto.builder().idBulto(1L).cliente(cliente).numero(2).sucursal(papel.getEmpaque().getSucursal())
                .fechaCreacion(LocalDateTime.of(2026, 12, 2, 9, 30)).build();
        armado.getDetalles().add(BultoDetalle.builder().bulto(armado).empaqueDetalle(papel).cantidad(2).build());
        when(bultoRepository.findById(1L)).thenReturn(Optional.of(armado));

        byte[] pdf = service.etiqueta(1L);

        assertEquals("%PDF", new String(pdf, 0, 4));
        assertTrue(pdf.length > 500);
    }
}
