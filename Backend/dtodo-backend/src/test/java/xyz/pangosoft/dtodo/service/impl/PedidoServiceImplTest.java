package xyz.pangosoft.dtodo.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Collections;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import xyz.pangosoft.dtodo.dto.PedidoDetalleDto;
import xyz.pangosoft.dtodo.error.exceptions.NotFoundException;
import xyz.pangosoft.dtodo.error.exceptions.ReglaNegocioException;
import xyz.pangosoft.dtodo.model.Cliente;
import xyz.pangosoft.dtodo.model.DetalleProforma;
import xyz.pangosoft.dtodo.model.Producto;
import xyz.pangosoft.dtodo.model.Proforma;
import xyz.pangosoft.dtodo.model.ProformaEtapa;
import xyz.pangosoft.dtodo.model.Usuario;
import xyz.pangosoft.dtodo.model.enums.EstadoAutorizacionEnum;
import xyz.pangosoft.dtodo.model.enums.EstadoPedidoEnum;
import xyz.pangosoft.dtodo.model.enums.TipoProformaEnum;
import xyz.pangosoft.dtodo.repository.IProformaEntregaRepository;
import xyz.pangosoft.dtodo.repository.IProformaEtapaRepository;
import xyz.pangosoft.dtodo.repository.IProformaRepository;
import xyz.pangosoft.dtodo.service.IAmbitoVendedorService;
import xyz.pangosoft.dtodo.service.IProformaAuditoriaService;
import xyz.pangosoft.dtodo.service.IUsuarioService;

class PedidoServiceImplTest {

    private final IProformaRepository proformaRepository = mock(IProformaRepository.class);
    private final xyz.pangosoft.dtodo.repository.IUsuarioRepository usuarioRepository = mock(xyz.pangosoft.dtodo.repository.IUsuarioRepository.class);
    private final IProformaEtapaRepository etapaRepository = mock(IProformaEtapaRepository.class);
    private final IAmbitoVendedorService ambito = mock(IAmbitoVendedorService.class);
    private final IUsuarioService usuarioService = mock(IUsuarioService.class);
    private final IProformaAuditoriaService auditoria = mock(IProformaAuditoriaService.class);
    private final xyz.pangosoft.dtodo.repository.IEmpaqueRepository empaqueRepository = mock(xyz.pangosoft.dtodo.repository.IEmpaqueRepository.class);
    private final xyz.pangosoft.dtodo.repository.IBultoRepository bultoRepository = mock(xyz.pangosoft.dtodo.repository.IBultoRepository.class);
    private final PedidoServiceImpl service =
            new PedidoServiceImpl(proformaRepository, etapaRepository, mock(IProformaEntregaRepository.class), ambito,
                    usuarioService, usuarioRepository, auditoria, empaqueRepository, bultoRepository);

    @BeforeEach
    void sesion() {
        when(ambito.idUsuarioActual()).thenReturn(9);
        when(ambito.idRepartidorForzado()).thenReturn(null);
        when(usuarioService.findById(21)).thenReturn(Usuario.builder().idUsuario(21).primerNombre("David").apellido("Aguilar")
                .enabled(true).roles(java.util.Collections.singletonList(xyz.pangosoft.dtodo.model.Role.builder().role("ROLE_REPARTIDOR").build())).build());
        when(usuarioService.findById(9)).thenReturn(Usuario.builder().idUsuario(9).primerNombre("Irene").apellido("Ortega").build());
        when(auditoria.motivoObligatorio(any(), any())).thenAnswer(inv -> {
            String motivo = inv.getArgument(0);
            if (motivo == null || motivo.trim().isEmpty()) {
                throw new ReglaNegocioException("Indique el motivo");
            }
            return motivo.trim();
        });
    }

    private Proforma pedido(EstadoPedidoEnum estado) {
        Proforma proforma = new Proforma();
        proforma.setIdProforma(7L);
        proforma.setNoProforma("123P");
        proforma.setTipoProforma(TipoProformaEnum.MAYORISTA);
        proforma.setEstadoPedido(estado);
        when(proformaRepository.findById(7L)).thenReturn(Optional.of(proforma));
        return proforma;
    }

    private ProformaEtapa etapaGuardada() {
        ArgumentCaptor<ProformaEtapa> captor = ArgumentCaptor.forClass(ProformaEtapa.class);
        verify(etapaRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void bodegaAvanzaElPedidoEtapaPorEtapaYDejaQuienYCuando() {
        Proforma proforma = pedido(EstadoPedidoEnum.CONFIRMADA);

        service.avanzar(7L, "  Irene Ortega  ", null);
        assertEquals(EstadoPedidoEnum.EN_PREPARACION, proforma.getEstadoPedido());
        ProformaEtapa etapa = etapaGuardada();
        assertEquals(EstadoPedidoEnum.EN_PREPARACION, etapa.getEtapa());
        assertEquals("Irene Ortega", etapa.getResponsable());
        assertEquals(Integer.valueOf(9), etapa.getUsuario().getIdUsuario());
        assertTrue(etapa.getFecha() != null);

        service.avanzar(7L, null, null);
        assertEquals(EstadoPedidoEnum.LISTO_PARA_EMPAQUE, proforma.getEstadoPedido());
        service.avanzar(7L, null, null);
        assertEquals(EstadoPedidoEnum.EMPACADA, proforma.getEstadoPedido());
        service.avanzar(7L, "", 21);
        assertEquals(EstadoPedidoEnum.EN_RUTA, proforma.getEstadoPedido());
        assertEquals(Integer.valueOf(21), proforma.getRepartidor().getIdUsuario());
    }

    @Test
    void unPedidoQueYaSalioARutaNoAvanzaEnBodega() {
        pedido(EstadoPedidoEnum.EN_RUTA);

        ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.avanzar(7L, null, null));

        assertTrue(error.getMessage().contains("ya salió a ruta"));
        verify(etapaRepository, never()).save(any());
    }

    @Test
    void unPedidoEntregadoNoAvanza() {
        pedido(EstadoPedidoEnum.ENTREGADA_PARCIAL);

        ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.avanzar(7L, null, null));

        assertTrue(error.getMessage().contains("ya se entregó"));
    }

    @Test
    void conElDescuentoPendienteORechazadoNoSePreparaElPedido() {
        Proforma proforma = pedido(EstadoPedidoEnum.CONFIRMADA);
        proforma.setEstadoAutorizacion(EstadoAutorizacionEnum.PENDIENTE);
        ReglaNegocioException pendiente = assertThrows(ReglaNegocioException.class, () -> service.avanzar(7L, null, null));
        assertTrue(pendiente.getMessage().contains("pendiente de autorización"));

        proforma.setEstadoAutorizacion(EstadoAutorizacionEnum.RECHAZADA);
        ReglaNegocioException rechazada = assertThrows(ReglaNegocioException.class, () -> service.avanzar(7L, null, null));
        assertTrue(rechazada.getMessage().contains("rechazado"));

        assertEquals(EstadoPedidoEnum.CONFIRMADA, proforma.getEstadoPedido());
        verify(etapaRepository, never()).save(any());

        proforma.setEstadoAutorizacion(EstadoAutorizacionEnum.APROBADA);
        service.avanzar(7L, null, null);
        assertEquals(EstadoPedidoEnum.EN_PREPARACION, proforma.getEstadoPedido());
    }

    @Test
    void elResponsableMuyLargoSeRechaza() {
        pedido(EstadoPedidoEnum.CONFIRMADA);

        assertThrows(ReglaNegocioException.class, () -> service.avanzar(7L, new String(new char[151]).replace('\0', 'a'), null));
    }

    @Test
    void unaProformaMinoristaOSinEtapaNoEsUnPedido() {
        Proforma minorista = pedido(EstadoPedidoEnum.CONFIRMADA);
        minorista.setTipoProforma(TipoProformaEnum.MINORISTA);
        assertThrows(NotFoundException.class, () -> service.avanzar(7L, null, null));
        assertThrows(NotFoundException.class, () -> service.detalle(7L));

        Proforma sinEtapa = pedido(null);
        assertThrows(NotFoundException.class, () -> service.avanzar(7L, null, null));

        when(proformaRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.detalle(99L));
        assertNull(sinEtapa.getEstadoPedido());
    }

    @Test
    void retrocederPideMotivoYVuelveUnaEtapa() {
        Proforma proforma = pedido(EstadoPedidoEnum.EMPACADA);

        assertThrows(ReglaNegocioException.class, () -> service.retroceder(7L, " "));
        assertEquals(EstadoPedidoEnum.EMPACADA, proforma.getEstadoPedido());

        service.retroceder(7L, "faltó un producto");

        assertEquals(EstadoPedidoEnum.LISTO_PARA_EMPAQUE, proforma.getEstadoPedido());
        ProformaEtapa etapa = etapaGuardada();
        assertEquals(EstadoPedidoEnum.LISTO_PARA_EMPAQUE, etapa.getEtapa());
        assertTrue(etapa.getMotivo().contains("faltó un producto"));

        service.retroceder(7L, "se mezcló con otro pedido");
        assertEquals(EstadoPedidoEnum.EN_PREPARACION, proforma.getEstadoPedido());
    }

    @Test
    void noSeRetrocedeDesdeLaPrimeraEtapaNiUnPedidoEntregado() {
        pedido(EstadoPedidoEnum.CONFIRMADA);
        assertThrows(ReglaNegocioException.class, () -> service.retroceder(7L, "motivo"));

        pedido(EstadoPedidoEnum.ENTREGADA);
        ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.retroceder(7L, "motivo"));
        assertTrue(error.getMessage().contains("ya se entregó"));
    }

    @Test
    void registrarConfirmacionDejaLaPrimeraEtapaSoloEnUnaMayoristaConfirmada() {
        Proforma mayorista = pedido(EstadoPedidoEnum.CONFIRMADA);
        service.registrarConfirmacion(mayorista);
        assertEquals(EstadoPedidoEnum.CONFIRMADA, etapaGuardada().getEtapa());

        Proforma minorista = new Proforma();
        minorista.setIdProforma(8L);
        minorista.setTipoProforma(TipoProformaEnum.MINORISTA);
        service.registrarConfirmacion(minorista);
        service.registrarConfirmacion(null);
        verify(etapaRepository, org.mockito.Mockito.times(1)).save(any());
    }

    @Test
    void editarUnPedidoEnPreparacionLoReiniciaYDejaConstancia() {
        Proforma proforma = pedido(EstadoPedidoEnum.EMPACADA);

        service.reiniciarSiEditado(proforma, "cambio de cantidad");

        assertEquals(EstadoPedidoEnum.CONFIRMADA, proforma.getEstadoPedido());
        ProformaEtapa etapa = etapaGuardada();
        assertEquals(EstadoPedidoEnum.CONFIRMADA, etapa.getEtapa());
        assertTrue(etapa.getMotivo().contains("EMPACADA"));
        assertTrue(etapa.getMotivo().contains("cambio de cantidad"));
    }

    @Test
    void editarUnPedidoConfirmadoEntregadoOSinEtapaNoCambiaNada() {
        for (EstadoPedidoEnum estado : new EstadoPedidoEnum[] { EstadoPedidoEnum.CONFIRMADA, EstadoPedidoEnum.ENTREGADA,
                EstadoPedidoEnum.ENTREGADA_PARCIAL, null }) {
            Proforma proforma = new Proforma();
            proforma.setEstadoPedido(estado);
            service.reiniciarSiEditado(proforma, "motivo");
            assertEquals(estado, proforma.getEstadoPedido());
        }
        service.reiniciarSiEditado(null, "motivo");
        verify(etapaRepository, never()).save(any());
    }

    @Test
    void unPedidoEntregadoNoSePuedeEditar() {
        Proforma entregado = new Proforma();
        entregado.setNoProforma("9P");
        entregado.setEstadoPedido(EstadoPedidoEnum.ENTREGADA_PARCIAL);
        assertThrows(ReglaNegocioException.class, () -> service.exigirEditable(entregado));

        for (EstadoPedidoEnum etapa : new EstadoPedidoEnum[] { EstadoPedidoEnum.EMPACADA, EstadoPedidoEnum.EN_RUTA }) {
            Proforma empacado = new Proforma();
            empacado.setNoProforma("8P");
            empacado.setEstadoPedido(etapa);
            ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.exigirEditable(empacado));
            assertTrue(error.getMessage().contains("empacado"), etapa.name());
        }
        for (EstadoPedidoEnum etapa : new EstadoPedidoEnum[] { EstadoPedidoEnum.CONFIRMADA, EstadoPedidoEnum.EN_PREPARACION,
                EstadoPedidoEnum.LISTO_PARA_EMPAQUE }) {
            Proforma enCurso = new Proforma();
            enCurso.setEstadoPedido(etapa);
            service.exigirEditable(enCurso);
        }
        service.exigirEditable(new Proforma());
        service.exigirEditable(null);
    }

    @Test
    void laListaSinEtapaTraeLosPedidosPorEntregarYElVendedorSoloVeLosSuyos() {
        when(ambito.forzarUsuario(null)).thenReturn(5);
        when(proformaRepository.findPedidos(any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(Collections.emptyList());

        service.listar(3, null, LocalDate.of(2026, 10, 1), null);

        verify(proformaRepository).findPedidos(eq(TipoProformaEnum.MAYORISTA), eq(EstadoPedidoEnum.POR_ENTREGAR), eq(3),
                eq(5), eq(null), any(), any(), any());
    }

    @Test
    void laListaConUnaEtapaFiltraSoloPorEsa() {
        when(ambito.forzarUsuario(null)).thenReturn(null);
        when(proformaRepository.findPedidos(any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(Collections.emptyList());

        service.listar(null, EstadoPedidoEnum.EMPACADA, null, null);

        verify(proformaRepository).findPedidos(eq(TipoProformaEnum.MAYORISTA),
                eq(Collections.singletonList(EstadoPedidoEnum.EMPACADA)), eq(null), eq(null), eq(null), any(), any(), any());
    }

    @Test
    void elDetalleDeUnPedidoEmpacadoTraeSusBultosParaControlarlosAlEntregar() {
        Proforma proforma = pedido(EstadoPedidoEnum.EN_RUTA);
        xyz.pangosoft.dtodo.model.Empaque empaque = xyz.pangosoft.dtodo.model.Empaque.builder().idEmpaque(4L).idProforma(7L)
                .estado(xyz.pangosoft.dtodo.model.Empaque.CERRADO).cajasEstimadas(2).build();
        xyz.pangosoft.dtodo.model.Producto papel = new xyz.pangosoft.dtodo.model.Producto();
        papel.setNombre("Papel china");
        xyz.pangosoft.dtodo.model.EmpaqueDetalle linea = xyz.pangosoft.dtodo.model.EmpaqueDetalle.builder().empaque(empaque).producto(papel).build();
        xyz.pangosoft.dtodo.model.Bulto bulto = xyz.pangosoft.dtodo.model.Bulto.builder().numero(1).empaque(empaque).build();
        bulto.getDetalles().add(xyz.pangosoft.dtodo.model.BultoDetalle.builder().bulto(bulto).empaqueDetalle(linea).cantidad(6).build());
        when(empaqueRepository.findFirstByIdProformaOrderByIdEmpaqueDesc(7L)).thenReturn(java.util.Optional.of(empaque));
        when(bultoRepository.findByEmpaque_IdEmpaqueOrderByNumero(4L)).thenReturn(java.util.Collections.singletonList(bulto));

        PedidoDetalleDto detalle = service.detalle(7L);

        assertTrue(detalle.isConEmpaque());
        assertEquals(1, detalle.getBultos().size());
        assertEquals(2, detalle.getBultos().get(0).getTotal());
        assertEquals(6, detalle.getBultos().get(0).getUnidades());
        assertEquals("6 × Papel china", detalle.getBultos().get(0).getContenido().get(0));
    }

    @Test
    void elDetalleDeUnPedidoSinEmpaqueNoTraeBultosYSeEntregaComoSiempre() {
        pedido(EstadoPedidoEnum.EN_RUTA);

        PedidoDetalleDto detalle = service.detalle(7L);

        assertFalse(detalle.isConEmpaque());
        assertTrue(detalle.getBultos().isEmpty());
    }

    @Test
    void elDetalleTraeLineasOrdenadasPorProductoSinPrecios() {
        Proforma proforma = pedido(EstadoPedidoEnum.EN_PREPARACION);
        proforma.setObservaciones("empacar aparte");
        proforma.setCliente(Cliente.builder().nombre("ANA PEREZ").nombreNegocio("LIBRERIA ELIZYOV").direccion("Zona 1")
                .contacto("WENDY").telefonoContacto("5555-0000").build());
        proforma.setUsuario(Usuario.builder().primerNombre("Bryan").apellido("Vargas").build());
        proforma.getItemsProforma().add(linea("B-2", "REGLA", 5, null));
        proforma.getItemsProforma().add(linea("A-1", "CUADERNO", 10, "10 rojos"));

        PedidoDetalleDto detalle = service.detalle(7L);

        assertEquals("LIBRERIA ELIZYOV", detalle.getNegocio());
        assertEquals("Bryan Vargas", detalle.getVendedor());
        assertEquals("empacar aparte", detalle.getObservaciones());
        assertEquals(2, detalle.getLineas().size());
        assertEquals("CUADERNO", detalle.getLineas().get(0).getProducto());
        assertEquals("10 rojos", detalle.getLineas().get(0).getObservacion());
        assertEquals("REGLA", detalle.getLineas().get(1).getProducto());
        verify(ambito).exigirProformaPropia(proforma);
        verify(etapaRepository).findHistorial(7L);
    }

    private DetalleProforma linea(String codigo, String nombre, int cantidad, String observacion) {
        DetalleProforma linea = new DetalleProforma();
        linea.setProducto(Producto.builder().codProducto(codigo).nombre(nombre).build());
        linea.setCantidad(cantidad);
        linea.setObservacion(observacion);
        return linea;
    }

    // ---------------------------------------------------------------- piloto y alcance del repartidor

    @Test
    void cargarAUnaRutaExigeElegirUnPilotoQueSeaRepartidorActivo() {
        Proforma proforma = pedido(EstadoPedidoEnum.EMPACADA);

        assertThrows(ReglaNegocioException.class, () -> service.avanzar(7L, null, null));
        assertEquals(EstadoPedidoEnum.EMPACADA, proforma.getEstadoPedido());

        when(usuarioService.findById(30)).thenReturn(Usuario.builder().idUsuario(30).enabled(true)
                .roles(Collections.singletonList(xyz.pangosoft.dtodo.model.Role.builder().role("ROLE_COBRADOR").build())).build());
        ReglaNegocioException noEsRepartidor = assertThrows(ReglaNegocioException.class, () -> service.avanzar(7L, null, 30));
        assertTrue(noEsRepartidor.getMessage().contains("no es un repartidor"));

        when(usuarioService.findById(31)).thenReturn(Usuario.builder().idUsuario(31).enabled(false)
                .roles(Collections.singletonList(xyz.pangosoft.dtodo.model.Role.builder().role("ROLE_REPARTIDOR").build())).build());
        assertThrows(ReglaNegocioException.class, () -> service.avanzar(7L, null, 31));
        verify(etapaRepository, never()).save(any());

        service.avanzar(7L, null, 21);
        assertEquals(EstadoPedidoEnum.EN_RUTA, proforma.getEstadoPedido());
        assertTrue(etapaGuardada().getMotivo().contains("David Aguilar"));
    }

    @Test
    void elPilotoSoloSeIndicaAlCargarYLasOtrasEtapasLoIgnoran() {
        Proforma proforma = pedido(EstadoPedidoEnum.CONFIRMADA);

        service.avanzar(7L, null, 21);

        assertEquals(EstadoPedidoEnum.EN_PREPARACION, proforma.getEstadoPedido());
        assertEquals(null, proforma.getRepartidor());
    }

    @Test
    void elPilotoSeCambiaMientrasElPedidoEstaEnRutaOParcial() {
        Proforma proforma = pedido(EstadoPedidoEnum.EN_RUTA);

        service.asignarRepartidor(7L, 21);

        assertEquals(Integer.valueOf(21), proforma.getRepartidor().getIdUsuario());
        ProformaEtapa etapa = etapaGuardada();
        assertEquals(EstadoPedidoEnum.EN_RUTA, etapa.getEtapa());
        assertTrue(etapa.getMotivo().contains("Piloto asignado: David Aguilar"));

        pedido(EstadoPedidoEnum.EMPACADA);
        assertThrows(ReglaNegocioException.class, () -> service.asignarRepartidor(7L, 21));
        pedido(EstadoPedidoEnum.ENTREGADA);
        assertThrows(ReglaNegocioException.class, () -> service.asignarRepartidor(7L, 21));
    }

    @Test
    void elRepartidorSoloListaSusPedidosEnRutaOParciales() {
        when(ambito.idRepartidorForzado()).thenReturn(21);
        when(ambito.forzarUsuario(null)).thenReturn(null);
        when(proformaRepository.findPedidos(any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(Collections.emptyList());

        service.listar(null, null, null, null);

        verify(proformaRepository).findPedidos(eq(TipoProformaEnum.MAYORISTA),
                eq(java.util.Arrays.asList(EstadoPedidoEnum.EN_RUTA, EstadoPedidoEnum.ENTREGADA_PARCIAL)), eq(null), eq(null),
                eq(21), any(), any(), any());
    }

    @Test
    void siElRepartidorPideUnaEtapaQueNoEsDeRutaNoSeConsultaNada() {
        when(ambito.idRepartidorForzado()).thenReturn(21);

        assertTrue(service.listar(null, EstadoPedidoEnum.CONFIRMADA, null, null).isEmpty());

        verify(proformaRepository, never()).findPedidos(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void elDetalleNoSeEntregaAUnRepartidorQueNoEsElAsignado() {
        Proforma proforma = pedido(EstadoPedidoEnum.EN_RUTA);
        org.mockito.Mockito.doThrow(new NotFoundException("no es suyo")).when(ambito).exigirPedidoAsignado(proforma);

        assertThrows(NotFoundException.class, () -> service.detalle(7L));
    }

    @Test
    void laListaDeRepartidoresViveEnElRepositorio() {
        service.repartidores();

        verify(usuarioRepository).findRepartidores();
    }

    @Test
    void conElCreditoPendienteORechazadoNoSePreparaElPedido() {
        Proforma proforma = pedido(EstadoPedidoEnum.CONFIRMADA);
        proforma.setCreditoAutorizacion(EstadoAutorizacionEnum.PENDIENTE);
        ReglaNegocioException pendiente = assertThrows(ReglaNegocioException.class, () -> service.avanzar(7L, null, null));
        assertTrue(pendiente.getMessage().contains("límite de crédito"));

        proforma.setCreditoAutorizacion(EstadoAutorizacionEnum.RECHAZADA);
        ReglaNegocioException rechazada = assertThrows(ReglaNegocioException.class, () -> service.avanzar(7L, null, null));
        assertTrue(rechazada.getMessage().contains("rechazado"));
        assertEquals(EstadoPedidoEnum.CONFIRMADA, proforma.getEstadoPedido());
    }

    @Test
    void unPedidoQueSeRecogeEnTiendaOVaPorTransporteSaleSinPiloto() {
        Proforma proforma = pedido(EstadoPedidoEnum.EMPACADA);
        proforma.setModalidadEntrega(xyz.pangosoft.dtodo.model.enums.ModalidadEntregaEnum.TIENDA);

        service.avanzar(7L, null, null);

        assertEquals(EstadoPedidoEnum.EN_RUTA, proforma.getEstadoPedido());
        assertNull(proforma.getRepartidor());
        assertTrue(etapaGuardada().getMotivo().contains("recoge el cliente en la tienda"));
    }

    @Test
    void unPedidoPorRutaSigueExigiendoElPiloto() {
        pedido(EstadoPedidoEnum.EMPACADA);

        assertThrows(ReglaNegocioException.class, () -> service.avanzar(7L, null, null));
    }
}
