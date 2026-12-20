package xyz.pangosoft.dtodo.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import xyz.pangosoft.dtodo.dto.ComisionTiendaDto;
import xyz.pangosoft.dtodo.error.exceptions.ReglaNegocioException;
import xyz.pangosoft.dtodo.model.ComisionTiendaConfig;
import xyz.pangosoft.dtodo.model.ComisionTiendaLiquidacion;
import xyz.pangosoft.dtodo.model.Cliente;
import xyz.pangosoft.dtodo.model.Factura;
import xyz.pangosoft.dtodo.model.NotaCredito;
import xyz.pangosoft.dtodo.model.Proforma;
import xyz.pangosoft.dtodo.model.Ruta;
import xyz.pangosoft.dtodo.model.Usuario;
import xyz.pangosoft.dtodo.model.enums.TipoDocumentoOrigenEnum;
import xyz.pangosoft.dtodo.repository.IComisionTiendaConfigRepository;
import xyz.pangosoft.dtodo.repository.IComisionTiendaDeshechaRepository;
import xyz.pangosoft.dtodo.repository.IComisionTiendaLiquidacionRepository;
import xyz.pangosoft.dtodo.repository.IFacturaRepository;
import xyz.pangosoft.dtodo.repository.INotaCreditoRepository;
import xyz.pangosoft.dtodo.repository.IProformaRepository;
import xyz.pangosoft.dtodo.repository.IUsuarioRepository;
import xyz.pangosoft.dtodo.service.IAmbitoVendedorService;
import xyz.pangosoft.dtodo.service.IProformaAuditoriaService;
import xyz.pangosoft.dtodo.service.IUsuarioService;

class ComisionTiendaServiceImplTest {

    private IFacturaRepository facturaRepository;
    private INotaCreditoRepository notaRepository;
    private IProformaRepository proformaRepository;
    private IUsuarioService usuarioService;
    private IComisionTiendaConfigRepository configRepository;
    private IComisionTiendaLiquidacionRepository liquidacionRepository;
    private IComisionTiendaDeshechaRepository deshechaRepository;
    private IProformaAuditoriaService auditoria;
    private IAmbitoVendedorService ambito;
    private ComisionTiendaServiceImpl service;

    private Usuario ana;
    private Usuario brian;

    @BeforeEach
    void preparar() {
        facturaRepository = mock(IFacturaRepository.class);
        notaRepository = mock(INotaCreditoRepository.class);
        proformaRepository = mock(IProformaRepository.class);
        usuarioService = mock(IUsuarioService.class);
        configRepository = mock(IComisionTiendaConfigRepository.class);
        liquidacionRepository = mock(IComisionTiendaLiquidacionRepository.class);
        deshechaRepository = mock(IComisionTiendaDeshechaRepository.class);
        auditoria = mock(IProformaAuditoriaService.class);
        ambito = mock(IAmbitoVendedorService.class);
        service = new ComisionTiendaServiceImpl(facturaRepository, notaRepository, proformaRepository, mock(IUsuarioRepository.class),
                usuarioService, configRepository, liquidacionRepository, deshechaRepository, ambito, auditoria);
        when(configRepository.findFirstByOrderByFechaDescIdConfigDesc())
                .thenReturn(Optional.of(ComisionTiendaConfig.builder().porcentaje(new BigDecimal("0.50")).build()));
        when(liquidacionRepository.findByAnioAndTrimestre(2026, 1)).thenReturn(new ArrayList<>());
        when(facturaRepository.vigentesEntre(any(), any())).thenReturn(new ArrayList<>());
        when(notaRepository.findByEstadoNotAndFechaCreacionGreaterThanEqualAndFechaCreacionLessThan(any(), any(), any()))
                .thenReturn(new ArrayList<>());
        when(proformaRepository.findAllById(any())).thenReturn(new ArrayList<>());
        ana = usuario(1, "Ana", true);
        brian = usuario(2, "Brian", false);
    }

    private static Usuario usuario(int id, String nombre, boolean comisionTienda) {
        Usuario usuario = new Usuario();
        usuario.setIdUsuario(id);
        usuario.setPrimerNombre(nombre);
        usuario.setApellido("Prueba");
        usuario.setUsuario(nombre.toLowerCase());
        usuario.setEnabled(true);
        usuario.setComisionTienda(comisionTienda);
        return usuario;
    }

    private static Cliente clienteDeRuta(Usuario vendedor) {
        Cliente cliente = new Cliente();
        cliente.setNombre("Cliente de ruta");
        if (vendedor != null) {
            Ruta ruta = new Ruta();
            ruta.setVendedor(vendedor);
            cliente.setRuta(ruta);
        }
        return cliente;
    }

    private static Factura factura(long id, String total, Usuario usuario, Cliente cliente) {
        Factura factura = new Factura();
        factura.setIdFactura(id);
        factura.setNoFactura(id);
        factura.setTotal(new BigDecimal(total));
        factura.setUsuario(usuario);
        factura.setCliente(cliente);
        factura.setFecha(Date.from(LocalDate.of(2026, 2, 10).atStartOfDay(ZoneId.systemDefault()).toInstant()));
        return factura;
    }

    private static NotaCredito notaDe(Factura factura, String total) {
        NotaCredito nota = new NotaCredito();
        nota.setIdNotaCredito(77L);
        nota.setTipoDocumentoOrigen(TipoDocumentoOrigenEnum.FACTURA);
        nota.setCorrelativoFacturaSat("123");
        nota.setSerieFacturaSat("AB");
        nota.setTotal(new BigDecimal(total));
        nota.setFechaCreacion(LocalDateTime.of(2026, 3, 5, 10, 0));
        return nota;
    }

    @Test
    void elColaboradorYElVendedorDeRutaGananElMismoPorcentajeSobreLoFacturadoMenosLasNotasDeCredito() {
        Factura venta = factura(1, "10000.00", ana, clienteDeRuta(brian));
        venta.setSerieSat("AB");
        venta.setCorrelativoSat("123");
        when(facturaRepository.vigentesEntre(any(), any())).thenReturn(List.of(venta));
        when(notaRepository.findByEstadoNotAndFechaCreacionGreaterThanEqualAndFechaCreacionLessThan(any(), any(), any()))
                .thenReturn(List.of(notaDe(venta, "1000.00")));
        when(facturaRepository.findFacturaByCorrelativoSatAndSerieSat("123", "AB")).thenReturn(Optional.of(venta));

        ComisionTiendaDto avance = service.avance(2026, 1);

        assertEquals(2, avance.getFilas().size());
        avance.getFilas().forEach(fila -> {
            assertEquals(0, new BigDecimal("9000.00").compareTo(fila.getBase()), fila.getRol());
            assertEquals(0, new BigDecimal("45.00").compareTo(fila.getComision()), fila.getRol());
        });
        assertEquals(0, new BigDecimal("90.00").compareTo(avance.getTotalComision()));
        assertEquals(0, new BigDecimal("1000.00").compareTo(avance.getTotalNotasCredito()));
        assertEquals(LocalDate.of(2026, 3, 31), avance.getHasta());
    }

    @Test
    void sinLaComisionActivaElColaboradorNoCobraNiElVendedorDeRuta() {
        Usuario sinComision = usuario(3, "Luis", false);
        when(facturaRepository.vigentesEntre(any(), any())).thenReturn(List.of(factura(1, "500.00", sinComision, clienteDeRuta(brian))));

        assertTrue(service.avance(2026, 1).getFilas().isEmpty());
    }

    @Test
    void unPedidoFacturadoCuentaParaQuienRegistroElPedidoNoParaQuienFactura() {
        Usuario cajero = usuario(4, "Cajero", false);
        Factura venta = factura(1, "200.00", cajero, clienteDeRuta(brian));
        venta.setIdProformaOrigen(55L);
        Proforma pedido = new Proforma();
        pedido.setIdProforma(55L);
        pedido.setUsuario(ana);
        when(facturaRepository.vigentesEntre(any(), any())).thenReturn(List.of(venta));
        when(proformaRepository.findAllById(any())).thenReturn(List.of(pedido));

        ComisionTiendaDto avance = service.avance(2026, 1);

        assertEquals(2, avance.getFilas().size());
        assertTrue(avance.getFilas().stream().anyMatch(f -> f.getIdUsuario() == 1 && "COLABORADOR".equals(f.getRol())));
        assertTrue(avance.getFilas().stream().noneMatch(f -> f.getIdUsuario() == 4));
    }

    @Test
    void unClienteSinRutaSoloDaComisionAlColaborador() {
        when(facturaRepository.vigentesEntre(any(), any())).thenReturn(List.of(factura(1, "100.00", ana, clienteDeRuta(null))));

        ComisionTiendaDto avance = service.avance(2026, 1);

        assertEquals(1, avance.getFilas().size());
        assertEquals("COLABORADOR", avance.getFilas().get(0).getRol());
    }

    @Test
    void siElVendedorDeRutaEsElColaboradorNoCobraDosVeces() {
        when(facturaRepository.vigentesEntre(any(), any())).thenReturn(List.of(factura(1, "100.00", ana, clienteDeRuta(ana))));

        assertEquals(1, service.avance(2026, 1).getFilas().size());
    }

    @Test
    void liquidarGuardaLoDelTrimestreYNoDejaLiquidarDosVeces() {
        when(facturaRepository.vigentesEntre(any(), any())).thenReturn(List.of(factura(1, "1000.00", ana, clienteDeRuta(brian))));
        when(ambito.idUsuarioActual()).thenReturn(9);
        when(usuarioService.findById(9)).thenReturn(usuario(9, "Admin", false));
        when(usuarioService.findById(1)).thenReturn(ana);
        when(usuarioService.findById(2)).thenReturn(brian);

        service.liquidar(2026, 1);

        verify(liquidacionRepository).saveAll(any());

        ComisionTiendaLiquidacion guardada = ComisionTiendaLiquidacion.builder().anio(2026).trimestre(1).beneficiario(ana)
                .rol("COLABORADOR").facturado(new BigDecimal("1000.00")).notasCredito(BigDecimal.ZERO)
                .base(new BigDecimal("1000.00")).porcentaje(new BigDecimal("0.50")).comision(new BigDecimal("5.00"))
                .usuario(usuario(9, "Admin", false)).fecha(LocalDateTime.now()).build();
        when(liquidacionRepository.findByAnioAndTrimestre(2026, 1)).thenReturn(List.of(guardada));
        assertThrows(ReglaNegocioException.class, () -> service.liquidar(2026, 1));
    }

    @Test
    void unTrimestreEnCursoNoSeLiquida() {
        int anio = LocalDate.now().getYear();
        int trimestre = (LocalDate.now().getMonthValue() - 1) / 3 + 1;
        when(liquidacionRepository.findByAnioAndTrimestre(anio, trimestre)).thenReturn(new ArrayList<>());

        assertThrows(ReglaNegocioException.class, () -> service.liquidar(anio, trimestre));
        verify(liquidacionRepository, never()).saveAll(any());
    }

    @Test
    void reabrirUnTrimestreExigeQueEsteLiquidadoYUnMotivo() {
        when(liquidacionRepository.existsByAnioAndTrimestre(2026, 1)).thenReturn(false);
        assertThrows(ReglaNegocioException.class, () -> service.deshacer(2026, 1, "x"));

        when(liquidacionRepository.existsByAnioAndTrimestre(2026, 1)).thenReturn(true);
        when(auditoria.motivoObligatorio(any(), anyString())).thenThrow(new ReglaNegocioException("Falta el motivo"));
        assertThrows(ReglaNegocioException.class, () -> service.deshacer(2026, 1, null));
        verify(liquidacionRepository, never()).deleteByAnioAndTrimestre(2026, 1);
    }

    @Test
    void elPorcentajeDebeEstarEntreCeroYCien() {
        assertThrows(ReglaNegocioException.class, () -> service.guardarPorcentaje(BigDecimal.ZERO, null));
        assertThrows(ReglaNegocioException.class, () -> service.guardarPorcentaje(new BigDecimal("101"), null));
        assertThrows(ReglaNegocioException.class, () -> service.guardarPorcentaje(null, null));
    }

    @Test
    void losTrimestresSonDeCalendario() {
        assertEquals(LocalDate.of(2026, 1, 1), ComisionTiendaServiceImpl.inicio(2026, 1));
        assertEquals(LocalDate.of(2026, 4, 1), ComisionTiendaServiceImpl.inicio(2026, 2));
        assertEquals(LocalDate.of(2026, 7, 1), ComisionTiendaServiceImpl.inicio(2026, 3));
        assertEquals(LocalDate.of(2026, 10, 1), ComisionTiendaServiceImpl.inicio(2026, 4));
        assertThrows(ReglaNegocioException.class, () -> service.avance(2026, 5));
        assertFalse(Collections.emptyList().iterator().hasNext());
    }
}
