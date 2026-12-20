package xyz.pangosoft.dtodo.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import xyz.pangosoft.dtodo.dto.AgregarBultoDto;
import xyz.pangosoft.dtodo.dto.BultoDto;
import xyz.pangosoft.dtodo.dto.EmpaqueDto;
import xyz.pangosoft.dtodo.dto.GuardarEmpaqueDto;
import xyz.pangosoft.dtodo.dto.NoDespachadoDto;
import xyz.pangosoft.dtodo.error.exceptions.NotFoundException;
import xyz.pangosoft.dtodo.error.exceptions.ReglaNegocioException;
import xyz.pangosoft.dtodo.model.Bulto;
import xyz.pangosoft.dtodo.model.BultoDetalle;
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
import xyz.pangosoft.dtodo.repository.IBultoRepository;
import xyz.pangosoft.dtodo.repository.IDetalleProformaRepository;
import xyz.pangosoft.dtodo.repository.IEmpaqueRepository;
import xyz.pangosoft.dtodo.repository.IProformaRepository;
import xyz.pangosoft.dtodo.service.IAmbitoVendedorService;
import xyz.pangosoft.dtodo.service.IEmpaqueService;
import xyz.pangosoft.dtodo.service.IInventarioSucursalService;
import xyz.pangosoft.dtodo.service.IMovimientoProductoService;
import xyz.pangosoft.dtodo.service.IPedidoService;
import xyz.pangosoft.dtodo.service.IProformaAuditoriaService;
import xyz.pangosoft.dtodo.service.IProformaMayoristaService;
import xyz.pangosoft.dtodo.service.IUsuarioService;
import xyz.pangosoft.dtodo.util.PrecioConDescuento;

@Service
@RequiredArgsConstructor
public class EmpaqueServiceImpl implements IEmpaqueService {

    static final String ORIGEN = "EMPAQUE_PEDIDO";
    static final int MAX_OBSERVACION = 255;

    private final IEmpaqueRepository empaqueRepository;
    private final IBultoRepository bultoRepository;
    private final IDetalleProformaRepository detalleRepository;
    private final IProformaRepository proformaRepository;
    private final IPedidoService pedidoService;
    private final IProformaMayoristaService mayoristaService;
    private final IInventarioSucursalService inventarioService;
    private final IMovimientoProductoService movimientoService;
    private final IAmbitoVendedorService ambito;
    private final IUsuarioService usuarioService;
    private final IProformaAuditoriaService auditoria;

    // ------------------------------------------------------------------------------------------ abrir y consultar

    @Transactional
    @Override
    public EmpaqueDto abrir(Long idProforma) {
        Proforma pedido = pedidoService.obtenerPedido(idProforma);
        Empaque existente = empaqueRepository.findFirstByIdProformaOrderByIdEmpaqueDesc(idProforma).orElse(null);
        if (existente != null) {
            return aDto(existente, pedido);
        }
        if (pedido.getEstadoPedido() != EstadoPedidoEnum.LISTO_PARA_EMPAQUE) {
            throw new ReglaNegocioException("El pedido " + pedido.getNoProforma() + " debe estar «Listo para empaque» para empacarlo.");
        }
        if (pedido.getItemsProforma() == null || pedido.getItemsProforma().isEmpty()) {
            throw new ReglaNegocioException("El pedido " + pedido.getNoProforma() + " no tiene productos.");
        }
        Empaque empaque = Empaque.builder().idProforma(idProforma).sucursal(pedido.getSucursal()).estado(Empaque.ABIERTO)
                .usuarioAbre(usuarioSesion()).fechaApertura(LocalDateTime.now()).build();
        for (DetalleProforma linea : pedido.getItemsProforma()) {
            empaque.getDetalles().add(EmpaqueDetalle.builder().empaque(empaque).idDetalle(linea.getIdDetalle())
                    .producto(linea.getProducto()).cantidadPedida(linea.getCantidad()).cantidadEmpacada(0).build());
        }
        return aDto(empaqueRepository.save(empaque), pedido);
    }

    @Transactional(readOnly = true)
    @Override
    public EmpaqueDto delPedido(Long idProforma) {
        Proforma pedido = pedidoService.obtenerPedido(idProforma);
        return empaqueRepository.findFirstByIdProformaOrderByIdEmpaqueDesc(idProforma).map(empaque -> aDto(empaque, pedido)).orElse(null);
    }

    // ------------------------------------------------------------------------------------------ contar

    @Transactional
    @Override
    public EmpaqueDto guardar(Long idEmpaque, GuardarEmpaqueDto cuenta) {
        Empaque empaque = cargar(idEmpaque);
        exigirAbierto(empaque);
        aplicarCuenta(empaque, cuenta, false);
        return aDto(empaqueRepository.save(empaque), pedidoService.obtenerPedido(empaque.getIdProforma()));
    }

    /**
     * Guarda los motivos de lo que falta. Al cerrar el empaque se exige que todo lo que falta tenga su motivo.
     */
    private void aplicarCuenta(Empaque empaque, GuardarEmpaqueDto cuenta, boolean cerrando) {
        if (cuenta == null || cuenta.getLineas() == null) {
            throw new ReglaNegocioException("Indique lo que se empacó.");
        }
        Map<Long, EmpaqueDetalle> detalles = new HashMap<>();
        empaque.getDetalles().forEach(detalle -> detalles.put(detalle.getIdEmpaqueDetalle(), detalle));
        for (GuardarEmpaqueDto.Linea linea : cuenta.getLineas()) {
            EmpaqueDetalle detalle = linea == null || linea.getIdEmpaqueDetalle() == null ? null : detalles.get(linea.getIdEmpaqueDetalle());
            if (detalle == null) {
                throw new ReglaNegocioException("Una de las líneas no pertenece al empaque.");
            }
            // Lo empacado es lo que llevan los bultos: aquí solo se guardan los motivos de lo que falta.
            boolean falta = detalle.getCantidadEmpacada() < detalle.getCantidadPedida();
            detalle.setMotivoFaltante(falta ? linea.getMotivoFaltante() : null);
            detalle.setObservacionFaltante(falta ? limpiar(linea.getObservacionFaltante()) : null);
        }
        if (cerrando) {
            for (EmpaqueDetalle detalle : empaque.getDetalles()) {
                if (detalle.getCantidadEmpacada() < detalle.getCantidadPedida()) {
                    if (detalle.getMotivoFaltante() == null) {
                        throw new ReglaNegocioException("Indique por qué faltó " + nombre(detalle.getProducto()) + " ("
                                + (detalle.getCantidadPedida() - detalle.getCantidadEmpacada()) + " unidades).");
                    }
                    if (detalle.getMotivoFaltante() == MotivoFaltanteEnum.OTRO && detalle.getObservacionFaltante() == null) {
                        throw new ReglaNegocioException("Explique el motivo del faltante de " + nombre(detalle.getProducto()) + ".");
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------ bultos

    private List<Bulto> bultosDe(Empaque empaque) {
        return empaque.getIdEmpaque() == null ? new ArrayList<>() : bultoRepository.findByEmpaque_IdEmpaqueOrderByNumero(empaque.getIdEmpaque());
    }

    private static Bulto bultoAbierto(List<Bulto> bultos) {
        return bultos.stream().filter(bulto -> Bulto.ABIERTO.equals(bulto.getEstado())).findFirst().orElse(null);
    }

    private void exigirListoParaEmpacar(Proforma pedido) {
        if (pedido.getEstadoPedido() != EstadoPedidoEnum.LISTO_PARA_EMPAQUE) {
            throw new ReglaNegocioException("El pedido " + pedido.getNoProforma() + " ya no está «Listo para empaque».");
        }
    }

    private static EmpaqueDetalle detalleDe(Empaque empaque, Long idEmpaqueDetalle) {
        return empaque.getDetalles().stream().filter(d -> d.getIdEmpaqueDetalle() != null && d.getIdEmpaqueDetalle().equals(idEmpaqueDetalle))
                .findFirst().orElseThrow(() -> new ReglaNegocioException("La línea no pertenece al empaque."));
    }

    private static BultoDetalle lineaDelBulto(Bulto bulto, EmpaqueDetalle detalle) {
        return bulto.getDetalles().stream().filter(l -> l.getEmpaqueDetalle() == detalle
                || (l.getEmpaqueDetalle().getIdEmpaqueDetalle() != null
                        && l.getEmpaqueDetalle().getIdEmpaqueDetalle().equals(detalle.getIdEmpaqueDetalle()))).findFirst().orElse(null);
    }

    private static void limpiarMotivoSiCompleto(EmpaqueDetalle detalle) {
        if (detalle.getCantidadEmpacada() >= detalle.getCantidadPedida()) {
            detalle.setMotivoFaltante(null);
            detalle.setObservacionFaltante(null);
        }
    }

    @Transactional
    @Override
    public EmpaqueDto fijarCajas(Long idEmpaque, Integer cajas) {
        Empaque empaque = cargar(idEmpaque);
        exigirAbierto(empaque);
        if (cajas == null || cajas < 1) {
            throw new ReglaNegocioException("Indica cuántas cajas estimas (al menos 1).");
        }
        int mayor = bultosDe(empaque).stream().mapToInt(Bulto::getNumero).max().orElse(0);
        if (cajas < mayor) {
            throw new ReglaNegocioException("Ya hay " + mayor + " bultos: las cajas no pueden ser menos.");
        }
        empaque.setCajasEstimadas(cajas);
        return aDto(empaqueRepository.save(empaque), pedidoService.obtenerPedido(empaque.getIdProforma()));
    }

    @Transactional
    @Override
    public EmpaqueDto agregarAlBulto(Long idEmpaque, AgregarBultoDto solicitud) {
        Empaque empaque = cargar(idEmpaque);
        exigirAbierto(empaque);
        Proforma pedido = pedidoService.obtenerPedido(empaque.getIdProforma());
        exigirListoParaEmpacar(pedido);
        if (solicitud == null || solicitud.getCantidad() == null || solicitud.getCantidad() < 1) {
            throw new ReglaNegocioException("La cantidad que se agrega al bulto debe ser de al menos 1.");
        }
        EmpaqueDetalle detalle = detalleDe(empaque, solicitud.getIdEmpaqueDetalle());
        int cantidad = solicitud.getCantidad();
        if (detalle.getCantidadEmpacada() + cantidad > detalle.getCantidadPedida()) {
            throw new ReglaNegocioException("De " + nombre(detalle.getProducto()) + " se pidieron " + detalle.getCantidadPedida() + " y ya van "
                    + detalle.getCantidadEmpacada() + " en bultos: no caben " + cantidad + " más.");
        }
        List<Bulto> bultos = bultosDe(empaque);
        Bulto bulto = bultoAbierto(bultos);
        if (bulto == null) {
            int numero = bultos.stream().mapToInt(Bulto::getNumero).max().orElse(0) + 1;
            bulto = Bulto.builder().empaque(empaque).cliente(pedido.getCliente())
                    .sucursal(empaque.getSucursal() != null ? empaque.getSucursal() : pedido.getSucursal()).estado(Bulto.ABIERTO)
                    .usuario(usuarioSesion()).fechaCreacion(LocalDateTime.now()).numero(numero).build();
        }
        BultoDetalle linea = lineaDelBulto(bulto, detalle);
        if (linea == null) {
            bulto.getDetalles().add(BultoDetalle.builder().bulto(bulto).empaqueDetalle(detalle).cantidad(cantidad).build());
        } else {
            linea.setCantidad(linea.getCantidad() + cantidad);
        }
        detalle.setCantidadEmpacada(detalle.getCantidadEmpacada() + cantidad);
        limpiarMotivoSiCompleto(detalle);
        bultoRepository.save(bulto);
        empaqueRepository.save(empaque);
        return aDto(empaque, pedido);
    }

    @Transactional
    @Override
    public EmpaqueDto fijarEnBulto(Long idEmpaque, Long idBulto, AgregarBultoDto solicitud) {
        Empaque empaque = cargar(idEmpaque);
        exigirAbierto(empaque);
        Proforma pedido = pedidoService.obtenerPedido(empaque.getIdProforma());
        exigirListoParaEmpacar(pedido);
        if (solicitud == null || solicitud.getCantidad() == null || solicitud.getCantidad() < 0) {
            throw new ReglaNegocioException("La cantidad del bulto no es válida.");
        }
        List<Bulto> bultos = bultosDe(empaque);
        Bulto bulto = bultos.stream().filter(b -> b.getIdBulto() != null && b.getIdBulto().equals(idBulto)).findFirst()
                .orElseThrow(() -> new ReglaNegocioException("El bulto no pertenece al empaque."));
        EmpaqueDetalle detalle = detalleDe(empaque, solicitud.getIdEmpaqueDetalle());
        BultoDetalle linea = lineaDelBulto(bulto, detalle);
        int actual = linea == null ? 0 : linea.getCantidad();
        int nueva = detalle.getCantidadEmpacada() - actual + solicitud.getCantidad();
        if (nueva > detalle.getCantidadPedida()) {
            throw new ReglaNegocioException("De " + nombre(detalle.getProducto()) + " se pidieron " + detalle.getCantidadPedida()
                    + " y no se pueden empacar " + nueva + ".");
        }
        int mayor = bultos.stream().mapToInt(Bulto::getNumero).max().orElse(0);
        if (solicitud.getCantidad() == 0) {
            if (linea != null) {
                bulto.getDetalles().remove(linea);
            }
        } else if (linea == null) {
            bulto.getDetalles().add(BultoDetalle.builder().bulto(bulto).empaqueDetalle(detalle).cantidad(solicitud.getCantidad()).build());
        } else {
            linea.setCantidad(solicitud.getCantidad());
        }
        detalle.setCantidadEmpacada(nueva);
        limpiarMotivoSiCompleto(detalle);
        if (bulto.getDetalles().isEmpty()) {
            if (Bulto.CERRADO.equals(bulto.getEstado()) && bulto.getNumero() != mayor) {
                throw new ReglaNegocioException("Un bulto cerrado no puede quedar vacío, salvo el último. Pasa sus productos a otro bulto.");
            }
            bultoRepository.delete(bulto);
        } else {
            bultoRepository.save(bulto);
        }
        empaqueRepository.save(empaque);
        return aDto(empaque, pedido);
    }

    @Transactional
    @Override
    public EmpaqueDto cerrarBulto(Long idEmpaque) {
        Empaque empaque = cargar(idEmpaque);
        exigirAbierto(empaque);
        Proforma pedido = pedidoService.obtenerPedido(empaque.getIdProforma());
        exigirListoParaEmpacar(pedido);
        Bulto bulto = bultoAbierto(bultosDe(empaque));
        if (bulto == null || bulto.getDetalles().isEmpty()) {
            throw new ReglaNegocioException("No hay un bulto abierto con productos para cerrar.");
        }
        if (empaque.getCajasEstimadas() == null) {
            throw new ReglaNegocioException("Indica cuántas cajas estimas para el pedido antes de cerrar el primer bulto.");
        }
        if (bulto.getNumero() > empaque.getCajasEstimadas()) {
            empaque.setCajasEstimadas(bulto.getNumero());
        }
        bulto.setEstado(Bulto.CERRADO);
        bulto.setTotalEtiqueta(empaque.getCajasEstimadas());
        bultoRepository.save(bulto);
        empaqueRepository.save(empaque);
        EmpaqueDto dto = aDto(empaque, pedido);
        dto.setBultoCerrado(bulto.getIdBulto());
        return dto;
    }

    @Transactional
    @Override
    public EmpaqueDto eliminarBulto(Long idEmpaque, Long idBulto) {
        Empaque empaque = cargar(idEmpaque);
        exigirAbierto(empaque);
        Proforma pedido = pedidoService.obtenerPedido(empaque.getIdProforma());
        exigirListoParaEmpacar(pedido);
        List<Bulto> bultos = bultosDe(empaque);
        Bulto bulto = bultos.stream().filter(b -> b.getIdBulto() != null && b.getIdBulto().equals(idBulto)).findFirst()
                .orElseThrow(() -> new ReglaNegocioException("El bulto no pertenece al empaque."));
        if (bulto.getNumero() != bultos.stream().mapToInt(Bulto::getNumero).max().orElse(0)) {
            throw new ReglaNegocioException("Solo se deshace el último bulto: así los números de las etiquetas no cambian.");
        }
        for (BultoDetalle linea : bulto.getDetalles()) {
            EmpaqueDetalle detalle = detalleDe(empaque, linea.getEmpaqueDetalle().getIdEmpaqueDetalle());
            detalle.setCantidadEmpacada(Math.max(0, detalle.getCantidadEmpacada() - linea.getCantidad()));
        }
        bultoRepository.delete(bulto);
        empaqueRepository.save(empaque);
        return aDto(empaque, pedido);
    }

    /** Al cerrar el empaque no puede quedar un bulto abierto con productos; las cajas finales son los bultos cerrados. */
    private void cerrarBultos(Empaque empaque) {
        List<Bulto> bultos = bultosDe(empaque);
        for (Bulto bulto : bultos) {
            if (Bulto.ABIERTO.equals(bulto.getEstado())) {
                if (!bulto.getDetalles().isEmpty()) {
                    throw new ReglaNegocioException("El bulto " + bulto.getNumero() + " sigue abierto con productos: ciérralo (se imprime su "
                            + "etiqueta) antes de cerrar el empaque.");
                }
                bultoRepository.delete(bulto);
            }
        }
        long cajas = bultos.stream().filter(bulto -> Bulto.CERRADO.equals(bulto.getEstado())).count();
        if (cajas > 0) {
            empaque.setCajasEstimadas((int) cajas);
        }
    }

    private static BultoDto aBultoDto(Bulto bulto, Empaque empaque, Proforma pedido) {
        BultoDto dto = new BultoDto();
        dto.setIdBulto(bulto.getIdBulto());
        dto.setIdCliente(pedido.getCliente() == null ? null : pedido.getCliente().getIdCliente());
        dto.setCliente(pedido.getCliente() == null ? null : pedido.getCliente().getNombre());
        dto.setNumero(bulto.getNumero());
        dto.setTotal(empaque.getCajasEstimadas() == null ? 0 : empaque.getCajasEstimadas());
        dto.setEstado(bulto.getEstado());
        dto.setEtiquetaDesactualizada(Bulto.CERRADO.equals(bulto.getEstado()) && bulto.getTotalEtiqueta() != null
                && !bulto.getTotalEtiqueta().equals(empaque.getCajasEstimadas()));
        dto.setUsuario(nombreUsuario(bulto.getUsuario()));
        dto.setFechaCreacion(bulto.getFechaCreacion());
        for (BultoDetalle detalle : bulto.getDetalles()) {
            BultoDto.Linea linea = new BultoDto.Linea();
            linea.setIdEmpaqueDetalle(detalle.getEmpaqueDetalle().getIdEmpaqueDetalle());
            linea.setIdProforma(pedido.getIdProforma());
            linea.setNoProforma(pedido.getNoProforma());
            linea.setCodigo(detalle.getEmpaqueDetalle().getProducto().getCodProducto());
            linea.setProducto(detalle.getEmpaqueDetalle().getProducto().getNombre());
            linea.setCantidad(detalle.getCantidad());
            dto.getLineas().add(linea);
        }
        return dto;
    }

    // ------------------------------------------------------------------------------------------ cerrar

    @Transactional
    @Override
    public EmpaqueDto cerrar(Long idEmpaque, GuardarEmpaqueDto cuenta) {
        Empaque empaque = cargar(idEmpaque);
        exigirAbierto(empaque);
        Proforma pedido = pedidoService.obtenerPedido(empaque.getIdProforma());
        if (pedido.getEstadoPedido() != EstadoPedidoEnum.LISTO_PARA_EMPAQUE) {
            throw new ReglaNegocioException("El pedido " + pedido.getNoProforma() + " ya no está «Listo para empaque».");
        }
        aplicarCuenta(empaque, cuenta, true);
        cerrarBultos(empaque);
        if (empaque.getDetalles().stream().noneMatch(detalle -> detalle.getCantidadEmpacada() > 0)) {
            throw new ReglaNegocioException("No hay nada empacado. Si no se despacha nada del pedido, anúlelo en lugar de empacarlo.");
        }
        Sucursal sucursal = empaque.getSucursal() != null ? empaque.getSucursal() : pedido.getSucursal();
        if (sucursal == null) {
            throw new ReglaNegocioException("El pedido " + pedido.getNoProforma() + " no tiene sucursal; no se sabe de dónde descontar el inventario.");
        }
        Map<Long, DetalleProforma> lineas = lineasPorId(pedido);
        for (DetalleProforma linea : lineas.values()) {
            if (valor(linea.getCantidadEntregada()) > 0) {
                throw new ReglaNegocioException("El pedido " + pedido.getNoProforma() + " ya tiene entregas registradas; no se puede empacar.");
            }
        }

        // Lo que hay que sacar del inventario: lo empacado que todavía no estaba descontado.
        Map<Integer, Integer> porProducto = new LinkedHashMap<>();
        Map<Integer, Producto> productos = new HashMap<>();
        for (EmpaqueDetalle detalle : empaque.getDetalles()) {
            DetalleProforma linea = lineas.get(detalle.getIdDetalle());
            if (linea == null) {
                throw new ReglaNegocioException("La proforma cambió desde que se abrió el empaque. Reabra el empaque desde cero.");
            }
            int aDescontar = Math.max(0, detalle.getCantidadEmpacada() - valor(linea.getCantidadDescontada()));
            detalle.setCantidadDescontada(aDescontar);
            if (aDescontar > 0) {
                porProducto.merge(detalle.getProducto().getIdProducto(), aDescontar, Integer::sum);
                productos.putIfAbsent(detalle.getProducto().getIdProducto(), detalle.getProducto());
            }
        }
        validarExistencias(sucursal, porProducto, productos);

        Usuario usuario = usuarioSesion();
        for (EmpaqueDetalle detalle : empaque.getDetalles()) {
            DetalleProforma linea = lineas.get(detalle.getIdDetalle());
            copiarLinea(detalle, linea);
            if (detalle.getCantidadDescontada() > 0) {
                movimientoService.save(movimiento(TipoMovimientoEnum.EMPAQUE_PEDIDO, detalle.getProducto(), detalle.getCantidadDescontada(),
                        sucursal, usuario, empaque.getIdEmpaque()));
                linea.setCantidadDescontada(valor(linea.getCantidadDescontada()) + detalle.getCantidadDescontada());
            }
            ajustarLinea(pedido, detalle, linea);
        }
        recalcularTotal(pedido);
        empaque.setSucursal(sucursal);
        empaque.setEstado(Empaque.CERRADO);
        empaque.setUsuarioCierra(usuario);
        empaque.setFechaCierre(LocalDateTime.now());
        empaqueRepository.save(empaque);
        proformaRepository.save(pedido);
        mayoristaService.evaluarCredito(pedido);
        pedidoService.cambiarEstado(pedido, EstadoPedidoEnum.EMPACADA, nombreUsuario(usuario), notaDeCierre(empaque));
        return aDto(empaque, pedido);
    }

    /** La línea de la proforma con lo empacado: menos unidades (con su importe) o, si no se empacó nada, fuera de la proforma. */
    private void ajustarLinea(Proforma pedido, EmpaqueDetalle detalle, DetalleProforma linea) {
        if (detalle.getCantidadEmpacada() >= detalle.getCantidadPedida()) {
            return;
        }
        if (detalle.getCantidadEmpacada() == 0) {
            detalle.setLineaEliminada(true);
            pedido.getItemsProforma().remove(linea);
            detalleRepository.delete(linea);
            return;
        }
        int cantidad = detalle.getCantidadEmpacada();
        BigDecimal lista = precioLista(linea);
        BigDecimal descuento = linea.getDescuento() == null ? BigDecimal.ZERO : new BigDecimal(Float.toString(linea.getDescuento()));
        linea.setCantidad(cantidad);
        linea.setSubTotal(lista.multiply(new BigDecimal(cantidad)).setScale(2, RoundingMode.HALF_UP));
        linea.setSubTotalDescuento(PrecioConDescuento.importe(lista, descuento, cantidad));
        linea.setNuevoPrecioVenta(PrecioConDescuento.unitario(lista, descuento));
    }

    static BigDecimal precioLista(DetalleProforma linea) {
        if (linea.getPrecioUnitario() != null) {
            return linea.getPrecioUnitario();
        }
        return linea.getProducto().getPrecioVenta();
    }

    private static void copiarLinea(EmpaqueDetalle detalle, DetalleProforma linea) {
        detalle.setDescuento(linea.getDescuento());
        detalle.setNuevoPrecioVenta(linea.getNuevoPrecioVenta());
        detalle.setSubTotal(linea.getSubTotal());
        detalle.setSubTotalDescuento(linea.getSubTotalDescuento());
        detalle.setPrecioUnitario(linea.getPrecioUnitario());
        detalle.setTipoDescuento(linea.getTipoDescuento());
        detalle.setPorcentajeSugerido(linea.getPorcentajeSugerido());
        detalle.setObservacionLinea(linea.getObservacion());
    }

    private static void recalcularTotal(Proforma pedido) {
        BigDecimal total = BigDecimal.ZERO;
        for (DetalleProforma linea : pedido.getItemsProforma()) {
            if (linea.getSubTotalDescuento() != null) {
                total = total.add(linea.getSubTotalDescuento());
            }
        }
        pedido.setTotal(total.setScale(2, RoundingMode.HALF_UP));
    }

    private static String notaDeCierre(Empaque empaque) {
        long conFaltante = empaque.getDetalles().stream().filter(d -> d.getCantidadEmpacada() < d.getCantidadPedida()).count();
        return conFaltante == 0 ? "Empaque cerrado: se empacó todo lo pedido."
                : "Empaque cerrado con faltantes en " + conFaltante + (conFaltante == 1 ? " producto" : " productos")
                        + "; la proforma quedó con lo empacado.";
    }

    // ------------------------------------------------------------------------------------------ reabrir

    @Transactional
    @Override
    public EmpaqueDto reabrir(Long idEmpaque, String motivo) {
        String motivoLimpio = auditoria.motivoObligatorio(motivo, "reabrir el empaque");
        Empaque empaque = cargar(idEmpaque);
        if (!Empaque.CERRADO.equals(empaque.getEstado())) {
            throw new ReglaNegocioException("El empaque no está cerrado.");
        }
        Proforma pedido = pedidoService.obtenerPedido(empaque.getIdProforma());
        if (pedido.getEstadoPedido() != EstadoPedidoEnum.EMPACADA) {
            throw new ReglaNegocioException("Solo se reabre un empaque mientras el pedido " + pedido.getNoProforma()
                    + " está «Empacado»; ya salió a ruta o se entregó.");
        }
        Map<Long, DetalleProforma> lineas = lineasPorId(pedido);
        Usuario usuario = usuarioSesion();
        Sucursal sucursal = empaque.getSucursal() != null ? empaque.getSucursal() : pedido.getSucursal();
        Set<DetalleProforma> originales = Collections.newSetFromMap(new IdentityHashMap<>());
        originales.addAll(lineas.values());
        List<EmpaqueDetalle> restauradas = new ArrayList<>();
        for (EmpaqueDetalle detalle : empaque.getDetalles()) {
            DetalleProforma linea = detalle.isLineaEliminada() ? null : lineas.get(detalle.getIdDetalle());
            if (detalle.getCantidadDescontada() > 0) {
                movimientoService.save(movimiento(TipoMovimientoEnum.ANULACION_EMPAQUE_PEDIDO, detalle.getProducto(),
                        detalle.getCantidadDescontada(), sucursal, usuario, empaque.getIdEmpaque()));
                if (linea != null) {
                    linea.setCantidadDescontada(Math.max(0, valor(linea.getCantidadDescontada()) - detalle.getCantidadDescontada()));
                }
                detalle.setCantidadDescontada(0);
            }
            if (detalle.isLineaEliminada()) {
                DetalleProforma restaurada = DetalleProforma.builder().cantidad(detalle.getCantidadPedida()).descuento(detalle.getDescuento())
                        .nuevoPrecioVenta(detalle.getNuevoPrecioVenta()).subTotal(detalle.getSubTotal())
                        .subTotalDescuento(detalle.getSubTotalDescuento()).precioUnitario(detalle.getPrecioUnitario())
                        .tipoDescuento(detalle.getTipoDescuento()).porcentajeSugerido(detalle.getPorcentajeSugerido())
                        .observacion(detalle.getObservacionLinea()).producto(detalle.getProducto()).build();
                pedido.getItemsProforma().add(restaurada);
                restauradas.add(detalle);
                detalle.setLineaEliminada(false);
            } else if (linea != null && detalle.getCantidadEmpacada() < detalle.getCantidadPedida()) {
                linea.setCantidad(detalle.getCantidadPedida());
                linea.setSubTotal(detalle.getSubTotal());
                linea.setSubTotalDescuento(detalle.getSubTotalDescuento());
                linea.setNuevoPrecioVenta(detalle.getNuevoPrecioVenta());
            }
        }
        recalcularTotal(pedido);
        pedido = proformaRepository.saveAndFlush(pedido);
        // Las líneas restauradas son nuevas: el empaque debe apuntar a su identificador nuevo.
        Iterator<DetalleProforma> nuevas = pedido.getItemsProforma().stream().filter(l -> !originales.contains(l)).iterator();
        for (EmpaqueDetalle detalle : restauradas) {
            if (nuevas.hasNext()) {
                detalle.setIdDetalle(nuevas.next().getIdDetalle());
            }
        }
        mayoristaService.evaluarCredito(pedido);
        empaque.setEstado(Empaque.ABIERTO);
        empaque.setUsuarioReabre(usuario);
        empaque.setFechaReapertura(LocalDateTime.now());
        empaque.setMotivoReapertura(motivoLimpio);
        empaque.setUsuarioCierra(null);
        empaque.setFechaCierre(null);
        empaqueRepository.save(empaque);
        proformaRepository.save(pedido);
        pedidoService.cambiarEstado(pedido, EstadoPedidoEnum.LISTO_PARA_EMPAQUE, nombreUsuario(usuario), "Empaque reabierto: " + motivoLimpio);
        return aDto(empaque, pedido);
    }

    // ------------------------------------------------------------------------------------------ no despachados

    @Transactional(readOnly = true)
    @Override
    public List<NoDespachadoDto> noDespachados(LocalDate desde, LocalDate hasta, Integer idCliente, Integer idSucursal) {
        LocalDate inicio = desde == null ? LocalDate.of(2000, 1, 1) : desde;
        LocalDate fin = hasta == null ? LocalDate.now() : hasta;
        if (fin.isBefore(inicio)) {
            throw new ReglaNegocioException("La fecha final no puede ser anterior a la inicial.");
        }
        return empaqueRepository.noDespachados(inicio.atStartOfDay(), fin.plusDays(1).atStartOfDay(), idCliente, idSucursal).stream()
                .map(EmpaqueServiceImpl::aNoDespachado).collect(Collectors.toList());
    }

    private static NoDespachadoDto aNoDespachado(Object[] fila) {
        NoDespachadoDto dto = new NoDespachadoDto();
        dto.setIdEmpaque((Long) fila[0]);
        dto.setIdProforma((Long) fila[1]);
        dto.setNoProforma((String) fila[2]);
        dto.setIdCliente((Integer) fila[3]);
        dto.setCliente((String) fila[4]);
        dto.setRuta((String) fila[5]);
        dto.setCodigo((String) fila[6]);
        dto.setProducto((String) fila[7]);
        dto.setCantidadPedida((Integer) fila[8]);
        dto.setCantidadEmpacada((Integer) fila[9]);
        dto.setFaltante(dto.getCantidadPedida() - dto.getCantidadEmpacada());
        dto.setMotivo((MotivoFaltanteEnum) fila[10]);
        dto.setObservacion((String) fila[11]);
        dto.setFechaCierre((LocalDateTime) fila[12]);
        dto.setSucursal((String) fila[13]);
        return dto;
    }

    // ------------------------------------------------------------------------------------------ apoyo

    private Empaque cargar(Long idEmpaque) {
        return empaqueRepository.findById(idEmpaque).orElseThrow(() -> new NotFoundException("El empaque solicitado no existe."));
    }

    private static void exigirAbierto(Empaque empaque) {
        if (!Empaque.ABIERTO.equals(empaque.getEstado())) {
            throw new ReglaNegocioException("El empaque ya está cerrado. Para corregirlo, un administrador debe reabrirlo.");
        }
    }

    private static Map<Long, DetalleProforma> lineasPorId(Proforma pedido) {
        Map<Long, DetalleProforma> lineas = new LinkedHashMap<>();
        for (DetalleProforma linea : pedido.getItemsProforma()) {
            lineas.put(linea.getIdDetalle(), linea);
        }
        return lineas;
    }

    private void validarExistencias(Sucursal sucursal, Map<Integer, Integer> porProducto, Map<Integer, Producto> productos) {
        for (Map.Entry<Integer, Integer> necesidad : porProducto.entrySet()) {
            Producto producto = productos.get(necesidad.getKey());
            InventarioSucursal inventario = inventarioService.obtenerParaActualizar(sucursal, producto);
            if (inventario.getStock() < necesidad.getValue()) {
                throw new ReglaNegocioException("No hay existencias suficientes de " + producto.getNombre() + " en " + sucursal.getNombre()
                        + ". Disponible: " + inventario.getStock() + ", empacado: " + necesidad.getValue()
                        + ". Empaque menos y registre el faltante.");
            }
        }
    }

    private EmpaqueDto aDto(Empaque empaque, Proforma pedido) {
        EmpaqueDto dto = new EmpaqueDto();
        dto.setIdEmpaque(empaque.getIdEmpaque());
        dto.setIdProforma(pedido.getIdProforma());
        dto.setNoProforma(pedido.getNoProforma());
        if (pedido.getCliente() != null) {
            dto.setIdCliente(pedido.getCliente().getIdCliente());
            dto.setCliente(pedido.getCliente().getNombre());
        }
        dto.setRuta(pedido.getRuta() == null ? null : pedido.getRuta().getNombre());
        dto.setModalidadEntrega(pedido.getModalidadEntrega());
        dto.setEstadoPedido(pedido.getEstadoPedido());
        dto.setEstado(empaque.getEstado());
        dto.setSucursal(empaque.getSucursal() == null ? null : empaque.getSucursal().getNombre());
        dto.setTotalPedido(pedido.getTotal());
        dto.setUsuarioAbre(nombreUsuario(empaque.getUsuarioAbre()));
        dto.setFechaApertura(empaque.getFechaApertura());
        dto.setUsuarioCierra(nombreUsuario(empaque.getUsuarioCierra()));
        dto.setFechaCierre(empaque.getFechaCierre());
        dto.setMotivoReapertura(empaque.getMotivoReapertura());
        dto.setCajasEstimadas(empaque.getCajasEstimadas());
        for (Bulto bulto : bultosDe(empaque)) {
            dto.getBultos().add(aBultoDto(bulto, empaque, pedido));
        }
        for (EmpaqueDetalle detalle : empaque.getDetalles()) {
            EmpaqueDto.Linea linea = new EmpaqueDto.Linea();
            linea.setIdEmpaqueDetalle(detalle.getIdEmpaqueDetalle());
            linea.setIdDetalle(detalle.getIdDetalle());
            linea.setIdProducto(detalle.getProducto().getIdProducto());
            linea.setCodigo(detalle.getProducto().getCodProducto());
            linea.setProducto(detalle.getProducto().getNombre());
            linea.setCantidadPedida(detalle.getCantidadPedida());
            linea.setCantidadEmpacada(detalle.getCantidadEmpacada());
            linea.setMotivoFaltante(detalle.getMotivoFaltante());
            linea.setObservacionFaltante(detalle.getObservacionFaltante());
            linea.setLineaEliminada(detalle.isLineaEliminada());
            if (Empaque.ABIERTO.equals(empaque.getEstado()) && empaque.getSucursal() != null) {
                linea.setExistenciaSucursal(inventarioService.obtenerStock(empaque.getSucursal().getIdSucursal(),
                        detalle.getProducto().getIdProducto()));
            }
            linea.setObservacion(detalle.getObservacionLinea() != null ? detalle.getObservacionLinea() : observacionActual(pedido, detalle));
            dto.getLineas().add(linea);
        }
        return dto;
    }

    private static String observacionActual(Proforma pedido, EmpaqueDetalle detalle) {
        return pedido.getItemsProforma().stream().filter(l -> detalle.getIdDetalle() != null && detalle.getIdDetalle().equals(l.getIdDetalle()))
                .findFirst().map(DetalleProforma::getObservacion).orElse(null);
    }

    private Usuario usuarioSesion() {
        Integer idUsuario = ambito.idUsuarioActual();
        if (idUsuario == null) {
            throw new ReglaNegocioException("No se pudo identificar al usuario de la sesión.");
        }
        return usuarioService.findById(idUsuario);
    }

    private MovimientoProducto movimiento(TipoMovimientoEnum tipo, Producto producto, int cantidad, Sucursal sucursal, Usuario usuario,
            Long idEmpaque) {
        return MovimientoProducto.builder().cantidad(cantidad).tipoDocumentoOrigen(ORIGEN).idDocumentoOrigen(idEmpaque).producto(producto)
                .usuario(usuario).sucursal(sucursal).tipoMovimiento(tipo).build();
    }

    private static String limpiar(String texto) {
        if (texto == null || texto.trim().isEmpty()) {
            return null;
        }
        String limpio = texto.trim();
        if (limpio.length() > MAX_OBSERVACION) {
            throw new ReglaNegocioException("La observación admite hasta " + MAX_OBSERVACION + " caracteres.");
        }
        return limpio;
    }

    private static String nombre(Producto producto) {
        return producto == null || producto.getNombre() == null ? "el producto" : producto.getNombre();
    }

    private static String nombreUsuario(Usuario usuario) {
        if (usuario == null) {
            return null;
        }
        return ((usuario.getPrimerNombre() == null ? "" : usuario.getPrimerNombre()) + " "
                + (usuario.getApellido() == null ? "" : usuario.getApellido())).trim();
    }

    private static int valor(Integer numero) {
        return numero == null ? 0 : numero;
    }
}
