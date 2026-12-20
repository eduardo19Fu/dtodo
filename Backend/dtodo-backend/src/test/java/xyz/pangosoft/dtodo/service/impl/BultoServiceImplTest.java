package xyz.pangosoft.dtodo.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import xyz.pangosoft.dtodo.dto.BultoDto;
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
import xyz.pangosoft.dtodo.repository.IBultoRepository;
import xyz.pangosoft.dtodo.repository.IProformaRepository;
import xyz.pangosoft.dtodo.service.IAmbitoVendedorService;
import xyz.pangosoft.dtodo.service.IUsuarioService;

class BultoServiceImplTest {

    private IBultoRepository bultoRepository;
    private BultoServiceImpl service;
    private Cliente cliente;
    private Empaque empaque;
    private EmpaqueDetalle papel;

    @BeforeEach
    void preparar() {
        bultoRepository = mock(IBultoRepository.class);
        IProformaRepository proformaRepository = mock(IProformaRepository.class);
        service = new BultoServiceImpl(bultoRepository, proformaRepository, mock(IAmbitoVendedorService.class), mock(IUsuarioService.class));
        Ruta ruta = new Ruta();
        ruta.setNombre("Ruta 1");
        cliente = new Cliente();
        cliente.setIdCliente(7);
        cliente.setNombre("Cliente de prueba");
        cliente.setRuta(ruta);
        Sucursal sucursal = new Sucursal();
        sucursal.setNombre("Central");
        empaque = Empaque.builder().idEmpaque(1L).idProforma(10L).sucursal(sucursal).estado(Empaque.CERRADO).cajasEstimadas(3).build();
        Producto producto = new Producto();
        producto.setIdProducto(1);
        producto.setNombre("Papel china");
        producto.setCodProducto("C1");
        papel = EmpaqueDetalle.builder().idEmpaqueDetalle(100L).empaque(empaque).producto(producto).cantidadPedida(10).cantidadEmpacada(10).build();
        Proforma pedido = new Proforma();
        pedido.setIdProforma(10L);
        pedido.setNoProforma("10P");
        when(proformaRepository.findById(10L)).thenReturn(Optional.of(pedido));
    }

    private Bulto bulto(int numero, String estado, Integer totalEtiqueta) {
        Bulto bulto = Bulto.builder().idBulto(50L + numero).cliente(cliente).empaque(empaque).numero(numero).estado(estado)
                .totalEtiqueta(totalEtiqueta).sucursal(empaque.getSucursal()).fechaCreacion(LocalDateTime.of(2026, 12, 2, 9, 30)).build();
        bulto.getDetalles().add(BultoDetalle.builder().bulto(bulto).empaqueDetalle(papel).cantidad(4).build());
        return bulto;
    }

    @Test
    void losBultosDelClienteTraenSuNumeroDeTotalYSuContenido() {
        when(bultoRepository.delClienteEmpacado(7)).thenReturn(List.of(bulto(1, Bulto.CERRADO, 3), bulto(2, Bulto.CERRADO, 3)));

        List<BultoDto> bultos = service.delCliente(7);

        assertEquals(2, bultos.size());
        assertEquals(3, bultos.get(0).getTotal());
        assertEquals(1, bultos.get(0).getNumero());
        assertEquals("10P", bultos.get(0).getLineas().get(0).getNoProforma());
        assertFalse(bultos.get(0).isEtiquetaDesactualizada());
    }

    @Test
    void unaEtiquetaImpresaConOtroTotalSeMarcaParaReimprimir() {
        when(bultoRepository.delClienteEmpacado(7)).thenReturn(List.of(bulto(1, Bulto.CERRADO, 2)));

        assertTrue(service.delCliente(7).get(0).isEtiquetaDesactualizada());
    }

    @Test
    void laEtiquetaEsUnPdfDelBultoNDeTotalDelPedido() {
        Bulto cerrado = bulto(2, Bulto.CERRADO, 3);
        when(bultoRepository.findById(52L)).thenReturn(Optional.of(cerrado));

        byte[] pdf = service.etiqueta(52L);

        assertEquals("%PDF", new String(pdf, 0, 4));
        assertTrue(pdf.length > 500);
    }

    @Test
    void unBultoAbiertoNoImprimeEtiqueta() {
        when(bultoRepository.findById(51L)).thenReturn(Optional.of(bulto(1, Bulto.ABIERTO, null)));

        assertThrows(ReglaNegocioException.class, () -> service.etiqueta(51L));
    }
}
