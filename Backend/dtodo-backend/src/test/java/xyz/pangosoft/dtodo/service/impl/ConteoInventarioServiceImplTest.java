package xyz.pangosoft.dtodo.service.impl;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import xyz.pangosoft.dtodo.dto.CapturaConteoRequest;
import xyz.pangosoft.dtodo.error.exceptions.ReglaNegocioException;
import xyz.pangosoft.dtodo.model.ConteoInventario;
import xyz.pangosoft.dtodo.model.ConteoInventarioDetalle;
import xyz.pangosoft.dtodo.model.InventarioSucursal;
import xyz.pangosoft.dtodo.model.MovimientoProducto;
import xyz.pangosoft.dtodo.model.Producto;
import xyz.pangosoft.dtodo.model.Sucursal;
import xyz.pangosoft.dtodo.model.Usuario;
import xyz.pangosoft.dtodo.model.enums.AlcanceConteoEnum;
import xyz.pangosoft.dtodo.model.enums.EstadoConteoEnum;
import xyz.pangosoft.dtodo.model.enums.TipoMovimientoEnum;
import xyz.pangosoft.dtodo.model.enums.TipoUbicacionConteoEnum;
import xyz.pangosoft.dtodo.repository.IConteoInventarioDetalleRepository;
import xyz.pangosoft.dtodo.repository.IConteoInventarioRepository;
import xyz.pangosoft.dtodo.repository.IInventarioBodegaRepository;
import xyz.pangosoft.dtodo.repository.IMarcaProductoRepository;
import xyz.pangosoft.dtodo.repository.IProductoRepository;
import xyz.pangosoft.dtodo.repository.ITipoProductoRepository;
import xyz.pangosoft.dtodo.service.IBodegaService;
import xyz.pangosoft.dtodo.service.IInventarioBodegaService;
import xyz.pangosoft.dtodo.service.IInventarioSucursalService;
import xyz.pangosoft.dtodo.service.IMovimientoProductoService;
import xyz.pangosoft.dtodo.service.ISucursalService;
import xyz.pangosoft.dtodo.service.IUsuarioService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConteoInventarioServiceImplTest {

    private final IConteoInventarioRepository conteos = mock(IConteoInventarioRepository.class);
    private final IConteoInventarioDetalleRepository detalles = mock(IConteoInventarioDetalleRepository.class);
    private final IProductoRepository productos = mock(IProductoRepository.class);
    private final IInventarioSucursalService inventario = mock(IInventarioSucursalService.class);
    private final IMovimientoProductoService movimientos = mock(IMovimientoProductoService.class);
    private final IUsuarioService usuarios = mock(IUsuarioService.class);

    private final ConteoInventarioServiceImpl service = new ConteoInventarioServiceImpl(conteos, detalles, productos,
            mock(ITipoProductoRepository.class), mock(IMarcaProductoRepository.class),
            mock(IInventarioBodegaRepository.class), inventario, mock(IInventarioBodegaService.class), movimientos,
            mock(ISucursalService.class), mock(IBodegaService.class), usuarios);

    private final Sucursal sucursal = Sucursal.builder().idSucursal(1).nombre("Central").build();
    private final Usuario usuario = Usuario.builder().idUsuario(7).usuario("admin").build();
    private final Producto producto = Producto.builder().idProducto(5).codProducto("A1").nombre("Vaso").build();
    private final ConteoInventario conteo = ConteoInventario.builder().idConteo(9L)
            .tipoUbicacion(TipoUbicacionConteoEnum.SUCURSAL).sucursal(sucursal).alcance(AlcanceConteoEnum.TODO)
            .estado(EstadoConteoEnum.ABIERTO).usuarioAbre(usuario).build();

    @BeforeEach
    void preparar() {
        when(usuarios.findById(7)).thenReturn(usuario);
        when(conteos.findParaActualizar(9L)).thenReturn(Optional.of(conteo));
        when(productos.findById(5)).thenReturn(Optional.of(producto));
    }

    @Test
    void laDiferenciaSeCalculaContraLaExistenciaAlMomentoDeContar() {
        ConteoInventarioDetalle linea = linea(100, null);
        when(detalles.findByConteo_IdConteoAndProducto_IdProducto(9L, 5)).thenReturn(Optional.of(linea));
        existencia(90);

        service.capturar(9L, captura(88), List.of(TipoUbicacionConteoEnum.SUCURSAL), 7);

        assertEquals(-2, linea.getDiferencia());
        assertEquals(90, linea.getExistenciaAlContar());
        assertEquals(100, linea.getExistenciaCorte());
    }

    @Test
    void noSePuedeCapturarEnUnConteoEnRevision() {
        conteo.setEstado(EstadoConteoEnum.EN_REVISION);

        assertThrows(ReglaNegocioException.class,
                () -> service.capturar(9L, captura(1), List.of(TipoUbicacionConteoEnum.SUCURSAL), 7));
    }

    @Test
    void aprobarAplicaLaDiferenciaComoMovimientoDeAjuste() {
        conteo.setEstado(EstadoConteoEnum.EN_REVISION);
        ConteoInventarioDetalle linea = linea(100, -2);
        when(detalles.findContadas(9L)).thenReturn(List.of(linea));
        existencia(85);

        service.aprobar(9L, 7);

        ArgumentCaptor<MovimientoProducto> captor = ArgumentCaptor.forClass(MovimientoProducto.class);
        verify(movimientos).save(captor.capture());
        assertEquals(TipoMovimientoEnum.AJUSTE_SALIDA, captor.getValue().getTipoMovimiento());
        assertEquals(2, captor.getValue().getCantidad());
        assertEquals("CONTEO_INVENTARIO", captor.getValue().getTipoDocumentoOrigen());
        assertEquals(EstadoConteoEnum.APROBADO, conteo.getEstado());
    }

    @Test
    void siUnaLineaQuedariaNegativaNoSeAplicaNada() {
        conteo.setEstado(EstadoConteoEnum.EN_REVISION);
        when(detalles.findContadas(9L)).thenReturn(List.of(linea(10, 3), linea(10, -5)));
        existencia(4);

        assertThrows(ReglaNegocioException.class, () -> service.aprobar(9L, 7));

        verify(movimientos, never()).save(any(MovimientoProducto.class));
        assertEquals(EstadoConteoEnum.EN_REVISION, conteo.getEstado());
    }

    @Test
    void unConteoAprobadoNoSeAplicaDosVeces() {
        conteo.setEstado(EstadoConteoEnum.APROBADO);

        assertThrows(ReglaNegocioException.class, () -> service.aprobar(9L, 7));

        verify(movimientos, never()).save(any(MovimientoProducto.class));
    }

    private void existencia(int stock) {
        when(inventario.obtenerParaActualizar(sucursal, producto))
                .thenReturn(InventarioSucursal.builder().stock(stock).build());
    }

    private ConteoInventarioDetalle linea(int corte, Integer diferencia) {
        return ConteoInventarioDetalle.builder().conteo(conteo).producto(producto).existenciaCorte(corte)
                .cantidadContada(diferencia == null ? null : corte + diferencia).diferencia(diferencia).build();
    }

    private static CapturaConteoRequest captura(int cantidad) {
        CapturaConteoRequest request = new CapturaConteoRequest();
        request.setIdProducto(5);
        request.setCantidad(cantidad);
        return request;
    }
}
