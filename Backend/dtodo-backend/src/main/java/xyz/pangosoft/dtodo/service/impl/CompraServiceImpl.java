package xyz.pangosoft.dtodo.service.impl;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import xyz.pangosoft.dtodo.dto.CompraDetalleDocumentoDto;
import xyz.pangosoft.dtodo.dto.CompraDto;
import xyz.pangosoft.dtodo.error.exceptions.BadRequestException;
import xyz.pangosoft.dtodo.error.exceptions.NotFoundException;
import xyz.pangosoft.dtodo.model.Bodega;
import xyz.pangosoft.dtodo.model.Compra;
import xyz.pangosoft.dtodo.model.CompraDetalle;
import xyz.pangosoft.dtodo.model.MovimientoProducto;
import xyz.pangosoft.dtodo.model.Producto;
import xyz.pangosoft.dtodo.model.Proveedor;
import xyz.pangosoft.dtodo.model.Sucursal;
import xyz.pangosoft.dtodo.model.Usuario;
import xyz.pangosoft.dtodo.model.enums.EstadoCompraEnum;
import xyz.pangosoft.dtodo.model.enums.TipoMovimientoBodegaEnum;
import xyz.pangosoft.dtodo.model.enums.TipoMovimientoEnum;
import xyz.pangosoft.dtodo.repository.ICompraRepository;
import xyz.pangosoft.dtodo.service.IBodegaService;
import xyz.pangosoft.dtodo.service.ICompraService;
import xyz.pangosoft.dtodo.service.IInventarioBodegaService;
import xyz.pangosoft.dtodo.service.IInventarioSucursalService;
import xyz.pangosoft.dtodo.service.IMovimientoProductoService;
import xyz.pangosoft.dtodo.service.IProductoService;
import xyz.pangosoft.dtodo.service.IProveedorService;
import xyz.pangosoft.dtodo.service.ISucursalService;
import xyz.pangosoft.dtodo.service.IUsuarioService;

@Service
@RequiredArgsConstructor
@Slf4j
public class CompraServiceImpl implements ICompraService {

	private static final String DOCUMENTO_ORIGEN = "COMPRA";

	private final ICompraRepository compraRepository;

	private final IProveedorService proveedorService;

	private final IUsuarioService usuarioService;

	private final ISucursalService sucursalService;

	private final IProductoService productoService;

	private final IMovimientoProductoService movimientoProductoService;

	private final IBodegaService bodegaService;

	private final IInventarioBodegaService inventarioBodegaService;

	private final IInventarioSucursalService inventarioSucursalService;

	@Transactional(readOnly = true)
	@Override
	public Page<CompraDto> findListado(String filtro, Integer idSucursal, Pageable pageable) {
		try {
			return compraRepository.findListado(filtro == null ? "" : filtro.trim(), idSucursal, pageable);
		} catch (DataAccessException e) {
			log.error("Error al consultar el listado paginado de compras: {}", e.getMessage());
			throw new xyz.pangosoft.dtodo.error.exceptions.DataAccessException("Ha ocurrido un error al consultar las compras", e);
		}
	}

	@Transactional(readOnly = true)
	@Override
	public Long totalCompras() {
		return compraRepository.count();
	}

	@Transactional(readOnly = true)
	@Override
	public Page<CompraDetalleDocumentoDto> findDetalleDto(Long idCompra, Pageable pageable) {
		if (!compraRepository.existsById(idCompra)) {
			throw new NotFoundException("La compra con ID " + idCompra + " no existe");
		}
		try {
			return compraRepository.findDetalleDto(idCompra, pageable).map(this::mapDetalleDocumentoDto);
		} catch (DataAccessException e) {
			log.error("Error al consultar el detalle de la compra {}: {}", idCompra, e.getMessage());
			throw new xyz.pangosoft.dtodo.error.exceptions.DataAccessException(
					"Ha ocurrido un error al consultar el detalle de la compra", e);
		}
	}

	private CompraDetalleDocumentoDto mapDetalleDocumentoDto(Object[] fila) {
		return new CompraDetalleDocumentoDto(
				((Number) fila[0]).longValue(),
				((Number) fila[1]).intValue(),
				(String) fila[2],
				(String) fila[3],
				((Number) fila[4]).intValue(),
				toBigDecimal(fila[5]),
				toBigDecimal(fila[6]));
	}

	private BigDecimal toBigDecimal(Object valor) {
		return valor instanceof BigDecimal ? (BigDecimal) valor : new BigDecimal(valor.toString());
	}

	@Transactional(readOnly = true)
	@Override
	public Compra findById(Long idCompra) {
		Optional<Compra> compra = compraRepository.findById(idCompra);
		if (compra.isPresent()) {
			return compra.get();
		}
		throw new NotFoundException("La compra: " + idCompra + ", no se encuentra registrada en la base de datos");
	}

	@Transactional(rollbackFor = { Exception.class, DataAccessException.class })
	@Override
	public Compra crear(Compra compra) {
		log.info("Registrando nueva compra, proveedor: {}", compra.getProveedor());

		if (compra.getItems() == null || compra.getItems().isEmpty()) {
			throw new BadRequestException("La compra debe incluir al menos un producto en el detalle.", null);
		}
		if (compra.getUsuario() == null || compra.getUsuario().getIdUsuario() == null) {
			throw new BadRequestException("La compra debe indicar el usuario que la registra.", null);
		}
		boolean haySucursal = compra.getSucursal() != null && compra.getSucursal().getIdSucursal() != null;
		boolean hayBodega = compra.getBodega() != null && compra.getBodega().getIdBodega() != null;
		if (haySucursal == hayBodega) {
			throw new BadRequestException(
					"La compra debe indicar si la mercadería ingresa a una sucursal o a una bodega (solo una de las dos).", null);
		}
		if (compra.getProveedor() == null || compra.getProveedor().getIdProveedor() == null) {
			throw new BadRequestException("La compra debe indicar el proveedor.", null);
		}

		Usuario usuario = usuarioService.findById(compra.getUsuario().getIdUsuario());
		Sucursal sucursal = haySucursal ? sucursalService.findById(compra.getSucursal().getIdSucursal()) : null;
		Bodega bodega = hayBodega ? bodegaService.findActivaById(compra.getBodega().getIdBodega()) : null;
		Proveedor proveedor = proveedorService.findById(compra.getProveedor().getIdProveedor());

		compra.setUsuario(usuario);
		compra.setSucursal(sucursal);
		compra.setBodega(bodega);
		compra.setProveedor(proveedor);
		compra.setEstado(EstadoCompraEnum.ACTIVA);
		if (compra.getCostoEnvio() == null) {
			compra.setCostoEnvio(BigDecimal.ZERO);
		}

		compra.setTotal(prepararDetalle(compra.getItems(), bodega, usuario).add(compra.getCostoEnvio()));

		Compra compraGuardada = compraRepository.save(compra);

		if (bodega != null) {
			String motivo = "Ingreso por la compra #" + compraGuardada.getIdCompra();
			compraGuardada.getItems().forEach(item -> inventarioBodegaService.registrarMovimiento(bodega,
					item.getProducto(), TipoMovimientoBodegaEnum.INGRESO_COMPRA, item.getCantidad(), motivo, usuario,
					DOCUMENTO_ORIGEN, compraGuardada.getIdCompra()));
		} else {
			compraGuardada.getItems().forEach(item -> movimientoProductoService.save(
					MovimientoProducto.builder()
							.tipoMovimiento(TipoMovimientoEnum.COMPRA)
							.tipoDocumentoOrigen(DOCUMENTO_ORIGEN)
							.idDocumentoOrigen(compraGuardada.getIdCompra())
							.usuario(usuario)
							.producto(item.getProducto())
							.sucursal(sucursal)
							.cantidad(item.getCantidad())
							.build()));
		}

		return compraGuardada;
	}

	@Transactional(rollbackFor = { Exception.class, DataAccessException.class })
	@Override
	public Compra actualizar(Long idCompra, Compra cambios, Integer idUsuario) {
		Compra compra = findByIdParaActualizar(idCompra);

		if (EstadoCompraEnum.ANULADA.equals(compra.getEstado())) {
			throw new BadRequestException("No se puede editar una compra anulada.", null);
		}
		if (cambios.getItems() == null || cambios.getItems().isEmpty()) {
			throw new BadRequestException("La compra debe incluir al menos un producto en el detalle.", null);
		}
		if (cambios.getProveedor() == null || cambios.getProveedor().getIdProveedor() == null) {
			throw new BadRequestException("La compra debe indicar el proveedor.", null);
		}

		Usuario usuario = usuarioService.findById(idUsuario);
		// El lugar de entrada no cambia: para moverla a otra sucursal o bodega se anula y se registra de nuevo
		Bodega bodega = compra.getBodega();
		List<CompraDetalle> nuevos = cambios.getItems();
		BigDecimal costoEnvio = cambios.getCostoEnvio() == null ? BigDecimal.ZERO : cambios.getCostoEnvio();
		BigDecimal total = prepararDetalle(nuevos, bodega, usuario).add(costoEnvio);

		// Diferencia de unidades por producto: solo eso se mueve en el inventario
		Map<Integer, Integer> diferencias = new TreeMap<>();
		Map<Integer, Producto> productos = new HashMap<>();
		acumular(compra.getItems(), -1, diferencias, productos);
		acumular(nuevos, 1, diferencias, productos);

		compra.setProveedor(proveedorService.findById(cambios.getProveedor().getIdProveedor()));
		compra.setFechaCompra(cambios.getFechaCompra());
		compra.setNoComprobante(cambios.getNoComprobante());
		compra.setTipoComprobante(cambios.getTipoComprobante());
		compra.setObservaciones(cambios.getObservaciones());
		compra.setCostoEnvio(costoEnvio);
		compra.setTotal(total);
		compra.getItems().clear();
		nuevos.forEach(item -> {
			item.setIdDetalle(null);
			compra.getItems().add(item);
		});

		Compra compraGuardada = compraRepository.save(compra);

		String motivo = "Corrección de la compra #" + idCompra;
		diferencias.forEach((idProducto, diferencia) -> {
			if (diferencia == 0) {
				return;
			}
			boolean entra = diferencia > 0;
			int cantidad = Math.abs(diferencia);
			if (bodega != null) {
				inventarioBodegaService.registrarMovimiento(bodega, productos.get(idProducto),
						entra ? TipoMovimientoBodegaEnum.INGRESO_COMPRA : TipoMovimientoBodegaEnum.ANULACION_COMPRA,
						cantidad, motivo, usuario, DOCUMENTO_ORIGEN, idCompra);
			} else {
				movimientoProductoService.save(MovimientoProducto.builder()
						.tipoMovimiento(entra ? TipoMovimientoEnum.COMPRA : TipoMovimientoEnum.ELIMINAR_COMPRA)
						.tipoDocumentoOrigen(DOCUMENTO_ORIGEN)
						.idDocumentoOrigen(idCompra)
						.usuario(usuario)
						.producto(productos.get(idProducto))
						.sucursal(compra.getSucursal())
						.cantidad(cantidad)
						.build());
			}
		});

		return compraGuardada;
	}

	/** Valida cada línea, registra los productos nuevos, calcula subtotales y devuelve la suma del detalle. */
	private BigDecimal prepararDetalle(List<CompraDetalle> items, Bodega bodega, Usuario usuario) {
		BigDecimal totalDetalle = BigDecimal.ZERO;
		for (CompraDetalle item : items) {
			if (item.getProducto() == null || item.getCantidad() == null || item.getCantidad() <= 0
					|| item.getPrecioUnitario() == null || item.getPrecioUnitario().compareTo(BigDecimal.ZERO) <= 0) {
				throw new BadRequestException(
						"El detalle de la compra contiene un producto, cantidad o precio unitario inválido.", null);
			}

			boolean productoNuevo = item.getProducto().getIdProducto() == null;
			Producto producto = productoNuevo
					? productoService.save(item.getProducto())
					: productoService.findById(item.getProducto().getIdProducto());
			if (productoNuevo && bodega != null) {
				// Todo producto debe tener al menos una fila de inventario de sucursal, igual que al crearlo desde Productos
				inventarioSucursalService.obtenerOCrear(sucursalParaProductosNuevos(bodega, usuario), producto);
			}

			item.setProducto(producto);
			item.setSubTotal(item.getPrecioUnitario().multiply(BigDecimal.valueOf(item.getCantidad())));
			totalDetalle = totalDetalle.add(item.getSubTotal());
		}
		return totalDetalle;
	}

	private void acumular(List<CompraDetalle> items, int signo, Map<Integer, Integer> diferencias,
			Map<Integer, Producto> productos) {
		items.forEach(item -> {
			Integer idProducto = item.getProducto().getIdProducto();
			diferencias.merge(idProducto, signo * item.getCantidad(), Integer::sum);
			productos.putIfAbsent(idProducto, item.getProducto());
		});
	}

	private Compra findByIdParaActualizar(Long idCompra) {
		return compraRepository.findByIdParaActualizar(idCompra).orElseThrow(() -> new NotFoundException(
				"La compra: " + idCompra + ", no se encuentra registrada en la base de datos"));
	}

	@Transactional(rollbackFor = { Exception.class, DataAccessException.class })
	@Override
	public Compra anular(Long idCompra, Integer idUsuario) {
		Compra compra = findByIdParaActualizar(idCompra);

		if (EstadoCompraEnum.ANULADA.equals(compra.getEstado())) {
			throw new BadRequestException("La compra ya se encuentra anulada.", null);
		}

		Usuario usuarioAnula = usuarioService.findById(idUsuario);

		compra.setEstado(EstadoCompraEnum.ANULADA);
		Compra compraAnulada = compraRepository.save(compra);

		if (compraAnulada.getBodega() != null) {
			// Se descuenta de la bodega donde ingresó; falla completo si ya no quedan las unidades
			String motivo = "Anulación de la compra #" + compraAnulada.getIdCompra();
			compraAnulada.getItems().forEach(item -> inventarioBodegaService.registrarMovimiento(
					compraAnulada.getBodega(), item.getProducto(), TipoMovimientoBodegaEnum.ANULACION_COMPRA,
					item.getCantidad(), motivo, usuarioAnula, DOCUMENTO_ORIGEN, compraAnulada.getIdCompra()));
			return compraAnulada;
		}

		compraAnulada.getItems().forEach(item -> movimientoProductoService.save(
				MovimientoProducto.builder()
						.tipoMovimiento(TipoMovimientoEnum.ELIMINAR_COMPRA)
						.tipoDocumentoOrigen(DOCUMENTO_ORIGEN)
						.idDocumentoOrigen(compraAnulada.getIdCompra())
						.usuario(usuarioAnula)
						.producto(item.getProducto())
						// Se revierte el stock a la sucursal donde ingresó la compra original, no a la del usuario que anula
						.sucursal(compraAnulada.getSucursal())
						.cantidad(item.getCantidad())
						.build()));

		return compraAnulada;
	}

	/** Sucursal donde queda visible un producto nuevo comprado para una bodega: la de la bodega o, si no tiene, la del usuario. */
	private Sucursal sucursalParaProductosNuevos(Bodega bodega, Usuario usuario) {
		Sucursal sucursal = bodega.getSucursal() != null ? bodega.getSucursal() : usuario.getSucursal();
		if (sucursal == null) {
			throw new BadRequestException("No se pueden crear productos nuevos: la bodega no tiene una sucursal asignada "
					+ "y tu usuario tampoco. Asigna una sucursal a la bodega e inténtalo de nuevo.", null);
		}
		return sucursal;
	}

}
