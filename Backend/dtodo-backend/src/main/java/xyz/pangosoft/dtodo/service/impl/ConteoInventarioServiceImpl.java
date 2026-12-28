package xyz.pangosoft.dtodo.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import xyz.pangosoft.dtodo.dto.AbrirConteoRequest;
import xyz.pangosoft.dtodo.dto.CapturaConteoRequest;
import xyz.pangosoft.dtodo.dto.ConteoDiferenciaDto;
import xyz.pangosoft.dtodo.dto.ConteoDto;
import xyz.pangosoft.dtodo.dto.ConteoLineaDto;
import xyz.pangosoft.dtodo.dto.ConteoResumenDto;
import xyz.pangosoft.dtodo.error.exceptions.NotFoundException;
import xyz.pangosoft.dtodo.error.exceptions.ReglaNegocioException;
import xyz.pangosoft.dtodo.model.Bodega;
import xyz.pangosoft.dtodo.model.ConteoInventario;
import xyz.pangosoft.dtodo.model.ConteoInventarioDetalle;
import xyz.pangosoft.dtodo.model.InventarioBodega;
import xyz.pangosoft.dtodo.model.MovimientoProducto;
import xyz.pangosoft.dtodo.model.Producto;
import xyz.pangosoft.dtodo.model.Usuario;
import xyz.pangosoft.dtodo.model.enums.AlcanceConteoEnum;
import xyz.pangosoft.dtodo.model.enums.EstadoConteoEnum;
import xyz.pangosoft.dtodo.model.enums.TipoMovimientoBodegaEnum;
import xyz.pangosoft.dtodo.model.enums.TipoMovimientoEnum;
import xyz.pangosoft.dtodo.model.enums.TipoUbicacionConteoEnum;
import xyz.pangosoft.dtodo.repository.IConteoInventarioDetalleRepository;
import xyz.pangosoft.dtodo.repository.IConteoInventarioRepository;
import xyz.pangosoft.dtodo.repository.IInventarioBodegaRepository;
import xyz.pangosoft.dtodo.repository.IProductoRepository;
import xyz.pangosoft.dtodo.repository.IMarcaProductoRepository;
import xyz.pangosoft.dtodo.repository.ITipoProductoRepository;
import xyz.pangosoft.dtodo.service.IBodegaService;
import xyz.pangosoft.dtodo.service.IConteoInventarioService;
import xyz.pangosoft.dtodo.service.IInventarioBodegaService;
import xyz.pangosoft.dtodo.service.IInventarioSucursalService;
import xyz.pangosoft.dtodo.service.IMovimientoProductoService;
import xyz.pangosoft.dtodo.service.ISucursalService;
import xyz.pangosoft.dtodo.service.IUsuarioService;
import xyz.pangosoft.dtodo.util.TerminosBusqueda;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConteoInventarioServiceImpl implements IConteoInventarioService {

    static final String DOCUMENTO_ORIGEN = "CONTEO_INVENTARIO";

    private final IConteoInventarioRepository conteoRepo;
    private final IConteoInventarioDetalleRepository detalleRepo;
    private final IProductoRepository productoRepo;
    private final ITipoProductoRepository tipoProductoRepo;
    private final IMarcaProductoRepository marcaRepo;
    private final IInventarioBodegaRepository inventarioBodegaRepo;
    private final IInventarioSucursalService inventarioSucursalService;
    private final IInventarioBodegaService inventarioBodegaService;
    private final IMovimientoProductoService movimientoProductoService;
    private final ISucursalService sucursalService;
    private final IBodegaService bodegaService;
    private final IUsuarioService usuarioService;

    @Transactional(readOnly = true)
    @Override
    public Page<ConteoDto> findListado(Collection<TipoUbicacionConteoEnum> tipos, EstadoConteoEnum estado, Pageable pageable) {
        return conteoRepo.findListado(tipos, estado, pageable).map(this::aDto);
    }

    @Transactional(readOnly = true)
    @Override
    public ConteoDto findById(Long idConteo, Collection<TipoUbicacionConteoEnum> tipos) {
        return aDto(visible(conteoRepo.findById(idConteo).orElseThrow(() -> noExiste(idConteo)), tipos));
    }

    @Transactional(readOnly = true)
    @Override
    public Page<ConteoLineaDto> findLineas(Long idConteo, Collection<TipoUbicacionConteoEnum> tipos, String vista,
            String filtro, Pageable pageable) {
        findById(idConteo, tipos);
        String[] t = TerminosBusqueda.dividir(filtro);
        return detalleRepo.findLineas(idConteo, vista, t[0], t[1], t[2], t[3], t[4], t[5], pageable);
    }

    @Transactional(readOnly = true)
    @Override
    public Page<ConteoDiferenciaDto> findDiferencias(Long idConteo, String vista, String filtro, Pageable pageable) {
        String[] t = TerminosBusqueda.dividir(filtro);
        return detalleRepo.findDiferencias(idConteo, vista, t[0], t[1], t[2], t[3], t[4], t[5], pageable);
    }

    @Transactional(readOnly = true)
    @Override
    public ConteoResumenDto resumir(Long idConteo) {
        return detalleRepo.resumir(idConteo);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public ConteoDto abrir(AbrirConteoRequest request, Integer idUsuario) {
        if (request.getTipoUbicacion() == null || request.getIdUbicacion() == null || request.getAlcance() == null) {
            throw new ReglaNegocioException("Debe indicar la ubicación y el alcance del conteo.");
        }
        AlcanceConteoEnum alcance = request.getAlcance();
        boolean porReferencia = alcance == AlcanceConteoEnum.CATEGORIA || alcance == AlcanceConteoEnum.MARCA;
        if (porReferencia && request.getIdReferencia() == null) {
            throw new ReglaNegocioException("Debe elegir la categoría o la marca a contar.");
        }
        List<String> codigos = request.getCodigos() == null ? List.of() : request.getCodigos().stream()
                .filter(c -> c != null && !c.isBlank()).map(String::trim).distinct().collect(Collectors.toList());
        if (alcance == AlcanceConteoEnum.PRODUCTOS && codigos.isEmpty()) {
            throw new ReglaNegocioException("Debe indicar los códigos de los productos a contar.");
        }
        String observaciones = request.getObservaciones() == null || request.getObservaciones().isBlank()
                ? null : request.getObservaciones().trim();
        if (observaciones != null && observaciones.length() > 500) {
            throw new ReglaNegocioException("Las observaciones no pueden superar los 500 caracteres.");
        }

        ConteoInventario conteo = ConteoInventario.builder()
                .tipoUbicacion(request.getTipoUbicacion())
                .estado(EstadoConteoEnum.ABIERTO)
                .alcance(alcance)
                .idReferenciaAlcance(porReferencia ? request.getIdReferencia() : null)
                .fechaCorte(LocalDateTime.now())
                .observaciones(observaciones)
                .usuarioAbre(usuarioService.findById(idUsuario))
                .build();
        boolean esSucursal = request.getTipoUbicacion() == TipoUbicacionConteoEnum.SUCURSAL;
        if (esSucursal) {
            conteoRepo.bloquearSucursal(request.getIdUbicacion());
            conteo.setSucursal(sucursalService.findById(request.getIdUbicacion()));
        } else {
            conteoRepo.bloquearBodega(request.getIdUbicacion());
            conteo.setBodega(bodegaService.findActivaById(request.getIdUbicacion()));
        }
        conteo.setDescripcionAlcance(describir(alcance, request.getIdReferencia(), codigos.size()));
        conteo = conteoRepo.saveAndFlush(conteo);

        Integer idTipo = alcance == AlcanceConteoEnum.CATEGORIA ? request.getIdReferencia() : null;
        Integer idMarca = alcance == AlcanceConteoEnum.MARCA ? request.getIdReferencia() : null;
        int porCodigos = alcance == AlcanceConteoEnum.PRODUCTOS ? 1 : 0;
        List<String> filtroCodigos = porCodigos == 1 ? codigos : List.of("");
        int lineas = esSucursal
                ? detalleRepo.crearLineasDeSucursal(conteo.getIdConteo(), request.getIdUbicacion(), idTipo, idMarca, porCodigos, filtroCodigos)
                : detalleRepo.crearLineasDeBodega(conteo.getIdConteo(), request.getIdUbicacion(), idTipo, idMarca, porCodigos, filtroCodigos);
        if (lineas == 0) {
            throw new ReglaNegocioException("No hay productos en el inventario de la ubicación para ese alcance.");
        }
        long traslapes = detalleRepo.contarTraslapes(conteo.getIdConteo(), request.getIdUbicacion());
        if (traslapes > 0) {
            throw new ReglaNegocioException(traslapes + " producto(s) ya están en otro conteo sin cerrar de esta ubicación.");
        }
        log.info("Conteo {} abierto con {} producto(s)", conteo.getIdConteo(), lineas);
        return aDto(conteo);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public ConteoLineaDto capturar(Long idConteo, CapturaConteoRequest request,
            Collection<TipoUbicacionConteoEnum> tipos, Integer idUsuario) {
        if (request.getCantidad() == null || request.getCantidad() < 0) {
            throw new ReglaNegocioException("La cantidad contada debe ser un número entero de 0 en adelante.");
        }
        ConteoInventario conteo = visible(conteoRepo.findParaActualizar(idConteo).orElseThrow(() -> noExiste(idConteo)), tipos);
        exigirEstado(conteo, EstadoConteoEnum.ABIERTO);

        Producto producto = resolverProducto(request);
        ConteoInventarioDetalle linea = detalleRepo
                .findByConteo_IdConteoAndProducto_IdProducto(idConteo, producto.getIdProducto())
                .orElseGet(() -> nuevaLinea(conteo, producto));

        // La existencia se toma al guardar: ya incluye todo lo que se movió desde el corte
        int existencia = existenciaActual(conteo, producto);
        Usuario usuario = usuarioService.findById(idUsuario);
        linea.setCantidadContada(request.getCantidad());
        linea.setExistenciaAlContar(existencia);
        linea.setDiferencia(request.getCantidad() - existencia);
        linea.setFechaConteo(LocalDateTime.now());
        linea.setUsuarioConteo(usuario);
        detalleRepo.save(linea);

        return new ConteoLineaDto(producto.getIdProducto(), producto.getCodProducto(), producto.getNombre(),
                linea.getCantidadContada(), linea.getFechaConteo(), usuario.getUsuario());
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public ConteoDto enviarARevision(Long idConteo) {
        ConteoInventario conteo = paraCambiarEstado(idConteo);
        exigirEstado(conteo, EstadoConteoEnum.ABIERTO);
        if (detalleRepo.countByConteo_IdConteoAndCantidadContadaNotNull(idConteo) == 0) {
            throw new ReglaNegocioException("Todavía no se ha contado ningún producto.");
        }
        conteo.setEstado(EstadoConteoEnum.EN_REVISION);
        return aDto(conteo);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public ConteoDto reabrir(Long idConteo) {
        ConteoInventario conteo = paraCambiarEstado(idConteo);
        exigirEstado(conteo, EstadoConteoEnum.EN_REVISION);
        conteo.setEstado(EstadoConteoEnum.ABIERTO);
        return aDto(conteo);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public ConteoDto anular(Long idConteo, Integer idUsuario) {
        ConteoInventario conteo = paraCambiarEstado(idConteo);
        if (conteo.getEstado() != EstadoConteoEnum.ABIERTO && conteo.getEstado() != EstadoConteoEnum.EN_REVISION) {
            throw new ReglaNegocioException("El conteo ya está cerrado.");
        }
        cerrar(conteo, EstadoConteoEnum.ANULADO, usuarioService.findById(idUsuario));
        return aDto(conteo);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public ConteoDto aprobar(Long idConteo, Integer idUsuario) {
        ConteoInventario conteo = paraCambiarEstado(idConteo);
        exigirEstado(conteo, EstadoConteoEnum.EN_REVISION);
        Usuario usuario = usuarioService.findById(idUsuario);
        List<ConteoInventarioDetalle> contadas = detalleRepo.findContadas(idConteo);

        // Primero se bloquea y valida todo: si algo quedaría negativo no se aplica ninguna línea
        List<String> negativos = new ArrayList<>();
        for (ConteoInventarioDetalle linea : contadas) {
            if (linea.getDiferencia() != 0
                    && existenciaActual(conteo, linea.getProducto()) + linea.getDiferencia() < 0) {
                negativos.add(linea.getProducto().getCodProducto() + " " + linea.getProducto().getNombre());
            }
        }
        if (!negativos.isEmpty()) {
            throw new ReglaNegocioException("Estos productos quedarían en negativo, reabra el conteo y vuelva a contarlos: "
                    + String.join(", ", negativos.subList(0, Math.min(10, negativos.size())))
                    + (negativos.size() > 10 ? " y " + (negativos.size() - 10) + " más" : "") + ".");
        }

        for (ConteoInventarioDetalle linea : contadas) {
            BigDecimal costo = linea.getProducto().getPrecioCompra();
            linea.setCostoUnitario(costo == null ? BigDecimal.ZERO : costo);
            if (linea.getDiferencia() != 0) {
                ajustar(conteo, linea, usuario);
                linea.setIncluido(true);
            }
        }
        cerrar(conteo, EstadoConteoEnum.APROBADO, usuario);
        log.info("Conteo {} aprobado por el usuario {}", idConteo, idUsuario);
        return aDto(conteo);
    }

    private void ajustar(ConteoInventario conteo, ConteoInventarioDetalle linea, Usuario usuario) {
        boolean sobrante = linea.getDiferencia() > 0;
        int cantidad = Math.abs(linea.getDiferencia());
        if (conteo.getTipoUbicacion() == TipoUbicacionConteoEnum.SUCURSAL) {
            movimientoProductoService.save(MovimientoProducto.builder()
                    .tipoMovimiento(sobrante ? TipoMovimientoEnum.AJUSTE_ENTRADA : TipoMovimientoEnum.AJUSTE_SALIDA)
                    .cantidad(cantidad)
                    .producto(linea.getProducto())
                    .sucursal(conteo.getSucursal())
                    .usuario(usuario)
                    .tipoDocumentoOrigen(DOCUMENTO_ORIGEN)
                    .idDocumentoOrigen(conteo.getIdConteo())
                    .build());
        } else {
            inventarioBodegaService.registrarMovimiento(conteo.getBodega(), linea.getProducto(),
                    sobrante ? TipoMovimientoBodegaEnum.AJUSTE_ENTRADA : TipoMovimientoBodegaEnum.AJUSTE_SALIDA,
                    cantidad, "Conteo de inventario #" + conteo.getIdConteo(), usuario,
                    DOCUMENTO_ORIGEN, conteo.getIdConteo());
        }
    }

    /** Existencia del sistema con la fila bloqueada, para que ningún movimiento la cambie hasta terminar. */
    private int existenciaActual(ConteoInventario conteo, Producto producto) {
        if (conteo.getTipoUbicacion() == TipoUbicacionConteoEnum.SUCURSAL) {
            return inventarioSucursalService.obtenerParaActualizar(conteo.getSucursal(), producto).getStock();
        }
        return inventarioBodegaRepo.findParaActualizar(conteo.getBodega().getIdBodega(), producto.getIdProducto())
                .map(InventarioBodega::getStock).orElse(0);
    }

    private Producto resolverProducto(CapturaConteoRequest request) {
        if (request.getIdProducto() != null) {
            return productoRepo.findById(request.getIdProducto())
                    .orElseThrow(() -> new ReglaNegocioException("El producto no existe."));
        }
        if (request.getCodigo() == null || request.getCodigo().isBlank()) {
            throw new ReglaNegocioException("Debe indicar el producto.");
        }
        List<Producto> productos = productoRepo.findByCodProducto(request.getCodigo().trim());
        if (productos.size() != 1) {
            throw new ReglaNegocioException(productos.isEmpty()
                    ? "No existe un producto con el código " + request.getCodigo().trim() + "."
                    : "Hay varios productos con ese código; búsquelo en la lista.");
        }
        return productos.get(0);
    }

    /** Producto hallado físicamente que no estaba en el inventario al abrir; solo si cabe en el alcance. */
    private ConteoInventarioDetalle nuevaLinea(ConteoInventario conteo, Producto producto) {
        boolean cabe = conteo.getAlcance() == AlcanceConteoEnum.TODO
                || (conteo.getAlcance() == AlcanceConteoEnum.CATEGORIA && producto.getTipoProducto() != null
                        && conteo.getIdReferenciaAlcance().equals(producto.getTipoProducto().getIdTipoProducto()))
                || (conteo.getAlcance() == AlcanceConteoEnum.MARCA && producto.getMarcaProducto() != null
                        && conteo.getIdReferenciaAlcance().equals(producto.getMarcaProducto().getIdMarcaProducto()));
        if (!cabe) {
            throw new ReglaNegocioException(producto.getNombre() + " no forma parte de este conteo.");
        }
        return ConteoInventarioDetalle.builder().conteo(conteo).producto(producto).existenciaCorte(0).build();
    }

    private String describir(AlcanceConteoEnum alcance, Integer idReferencia, int codigos) {
        switch (alcance) {
            case CATEGORIA:
                return "Categoría " + tipoProductoRepo.findById(idReferencia)
                        .orElseThrow(() -> new ReglaNegocioException("La categoría no existe.")).getTipoProducto();
            case MARCA:
                return "Marca " + marcaRepo.findById(idReferencia)
                        .orElseThrow(() -> new ReglaNegocioException("La marca no existe.")).getMarca();
            case PRODUCTOS:
                return "Lista de " + codigos + " producto(s)";
            default:
                return "Todo el inventario";
        }
    }

    private ConteoInventario paraCambiarEstado(Long idConteo) {
        return conteoRepo.findParaActualizar(idConteo).orElseThrow(() -> noExiste(idConteo));
    }

    private ConteoInventario visible(ConteoInventario conteo, Collection<TipoUbicacionConteoEnum> tipos) {
        if (!tipos.contains(conteo.getTipoUbicacion())) {
            throw noExiste(conteo.getIdConteo());
        }
        return conteo;
    }

    private static NotFoundException noExiste(Long idConteo) {
        return new NotFoundException("No existe el conteo " + idConteo + ".");
    }

    private static void exigirEstado(ConteoInventario conteo, EstadoConteoEnum estado) {
        if (conteo.getEstado() != estado) {
            throw new ReglaNegocioException("El conteo está en estado " + conteo.getEstado().name().replace('_', ' ')
                    + " y no permite esta acción.");
        }
    }

    private void cerrar(ConteoInventario conteo, EstadoConteoEnum estado, Usuario usuario) {
        conteo.setEstado(estado);
        conteo.setUsuarioCierra(usuario);
        conteo.setFechaCierre(LocalDateTime.now());
    }

    private ConteoDto aDto(ConteoInventario c) {
        String ubicacion = c.getTipoUbicacion() == TipoUbicacionConteoEnum.SUCURSAL
                ? c.getSucursal().getNombre() : c.getBodega().getNombre();
        return new ConteoDto(c.getIdConteo(), c.getTipoUbicacion(), ubicacion, c.getEstado(), c.getAlcance(),
                c.getDescripcionAlcance(), c.getFechaCorte(), c.getFechaCierre(), c.getUsuarioAbre().getUsuario(),
                c.getUsuarioCierra() == null ? null : c.getUsuarioCierra().getUsuario(), c.getObservaciones(),
                detalleRepo.countByConteo_IdConteo(c.getIdConteo()),
                detalleRepo.countByConteo_IdConteoAndCantidadContadaNotNull(c.getIdConteo()));
    }
}
