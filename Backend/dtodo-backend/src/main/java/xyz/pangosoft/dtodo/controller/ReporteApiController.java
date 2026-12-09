package xyz.pangosoft.dtodo.controller;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.annotation.Secured;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import xyz.pangosoft.dtodo.error.exceptions.BadRequestException;
import xyz.pangosoft.dtodo.dto.ReporteSelectorDto;
import xyz.pangosoft.dtodo.service.IReporteService;
import xyz.pangosoft.dtodo.service.IReporteSelectorService;

@RestController
@RequestMapping("/api/reportes")
@RequiredArgsConstructor
@Slf4j
public class ReporteApiController {

    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final IReporteService reporteService;
    private final IReporteSelectorService reporteSelectorService;

    @Secured({"ROLE_ADMIN", "ROLE_INVENTARIO"})
    @GetMapping("/filtros/sucursales")
    public ResponseEntity<List<ReporteSelectorDto>> sucursalesSelector() {
        return ResponseEntity.ok(reporteSelectorService.listarSucursales());
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/filtros/usuarios/cajeros")
    public ResponseEntity<List<ReporteSelectorDto>> cajerosSelector(
            @RequestParam(required = false) Integer idSucursal) {
        return ResponseEntity.ok(reporteSelectorService.listarCajeros(idSucursal));
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/filtros/usuarios/proformas")
    public ResponseEntity<List<ReporteSelectorDto>> usuariosProformasSelector(
            @RequestParam(required = false) Integer idSucursal) {
        return ResponseEntity.ok(reporteSelectorService.listarUsuariosProformas(idSucursal));
    }

    @Secured({"ROLE_ADMIN", "ROLE_BODEGA"})
    @GetMapping("/filtros/bodegas")
    public ResponseEntity<List<ReporteSelectorDto>> bodegasSelector() {
        return ResponseEntity.ok(reporteSelectorService.listarBodegas());
    }

    @Secured({"ROLE_ADMIN", "ROLE_INVENTARIO"})
    @GetMapping("/filtros/categorias")
    public ResponseEntity<List<ReporteSelectorDto>> categoriasSelector() {
        return ResponseEntity.ok(reporteSelectorService.listarCategorias());
    }

    @Secured({"ROLE_ADMIN", "ROLE_INVENTARIO"})
    @GetMapping("/filtros/clientes")
    public ResponseEntity<List<ReporteSelectorDto>> clientesSelector() {
        return ResponseEntity.ok(reporteSelectorService.listarClientes());
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/filtros/proveedores")
    public ResponseEntity<List<ReporteSelectorDto>> proveedoresSelector() {
        return ResponseEntity.ok(reporteSelectorService.listarProveedores());
    }

    @Secured({"ROLE_ADMIN", "ROLE_INVENTARIO"})
    @GetMapping("/filtros/productos")
    public ResponseEntity<List<ReporteSelectorDto>> productosSelector(
            @RequestParam(required = false) Integer idSucursal,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) {
        Integer sucursalEfectiva = resolverSucursal(idSucursal, jwt, authentication);
        return ResponseEntity.ok(reporteSelectorService.listarProductos(sucursalEfectiva));
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/ventas/poliza-individual")
    public ResponseEntity<byte[]> polizaIndividual(
            @RequestParam Integer idSucursal,
            @RequestParam Integer idUsuario,
            @RequestParam String fechaInicio,
            @RequestParam String fechaFin) {
        log.info("Generando póliza individual. sucursal={}, usuario={}, periodo={}..{}",
                idSucursal, idUsuario, fechaInicio, fechaFin);
        byte[] reporte = reporteService.generarPolizaIndividual(
                idSucursal, idUsuario, fechaInicio, fechaFin);
        return archivo(reporte, MediaType.APPLICATION_PDF,
                nombrePeriodo("poliza_individual", fechaInicio, fechaFin, "pdf"), true);
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/ventas/poliza-general")
    public ResponseEntity<byte[]> polizaGeneral(
            @RequestParam Integer idSucursal,
            @RequestParam String fechaInicio,
            @RequestParam String fechaFin) {
        log.info("Generando póliza general. sucursal={}, periodo={}..{}",
                idSucursal, fechaInicio, fechaFin);
        byte[] reporte = reporteService.generarPolizaGeneral(idSucursal, fechaInicio, fechaFin);
        return archivo(reporte, MediaType.APPLICATION_PDF,
                nombrePeriodo("poliza_general", fechaInicio, fechaFin, "pdf"), true);
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/ventas/productos")
    public ResponseEntity<byte[]> ventasProducto(
            @RequestParam Integer idSucursal,
            @RequestParam String fechaInicio,
            @RequestParam String fechaFin,
            @RequestParam(required = false) Integer idCategoria,
            @RequestParam(defaultValue = "PDF") String formato) {
        log.info("Generando ventas por producto. sucursal={}, categoría={}, formato={}, periodo={}..{}",
                idSucursal, idCategoria, formato, fechaInicio, fechaFin);
        byte[] reporte = reporteService.generarVentasProducto(
                idSucursal, fechaInicio, fechaFin, idCategoria, formato);
        boolean esPdf = "PDF".equalsIgnoreCase(formato);
        String extension = esPdf ? "pdf" : "xlsx";
        return archivo(reporte, esPdf ? MediaType.APPLICATION_PDF : XLSX_MEDIA_TYPE,
                nombrePeriodo("ventas_producto", fechaInicio, fechaFin, extension), esPdf);
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/ventas/clientes")
    public ResponseEntity<byte[]> ventasCliente(
            @RequestParam Integer idSucursal,
            @RequestParam String fechaInicio,
            @RequestParam String fechaFin,
            @RequestParam(required = false) Integer idCliente,
            @RequestParam(defaultValue = "PDF") String formato) {
        log.info("Generando ventas por cliente. sucursal={}, cliente={}, formato={}, periodo={}..{}",
                idSucursal, idCliente, formato, fechaInicio, fechaFin);
        byte[] reporte = reporteService.generarVentasCliente(
                idSucursal, fechaInicio, fechaFin, idCliente, formato);
        boolean esPdf = "PDF".equalsIgnoreCase(formato);
        String extension = esPdf ? "pdf" : "xlsx";
        return archivo(reporte, esPdf ? MediaType.APPLICATION_PDF : XLSX_MEDIA_TYPE,
                nombrePeriodo("ventas_cliente", fechaInicio, fechaFin, extension), esPdf);
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/ventas/rentabilidad-productos")
    public ResponseEntity<byte[]> rentabilidadProducto(
            @RequestParam Integer idSucursal,
            @RequestParam String fechaInicio,
            @RequestParam String fechaFin,
            @RequestParam(required = false) Integer idCategoria,
            @RequestParam(defaultValue = "PDF") String formato) {
        log.info("Generando rentabilidad por producto. sucursal={}, categoría={}, formato={}, periodo={}..{}",
                idSucursal, idCategoria, formato, fechaInicio, fechaFin);
        byte[] reporte = reporteService.generarRentabilidadProducto(
                idSucursal, fechaInicio, fechaFin, idCategoria, formato);
        boolean esPdf = "PDF".equalsIgnoreCase(formato);
        String extension = esPdf ? "pdf" : "xlsx";
        return archivo(reporte, esPdf ? MediaType.APPLICATION_PDF : XLSX_MEDIA_TYPE,
                nombrePeriodo("rentabilidad_producto", fechaInicio, fechaFin, extension), esPdf);
    }

    @Secured({"ROLE_ADMIN", "ROLE_INVENTARIO"})
    @GetMapping("/inventario/movimientos")
    public ResponseEntity<byte[]> movimientosInventario(
            @RequestParam(required = false) Integer idSucursal,
            @RequestParam String fechaInicio,
            @RequestParam String fechaFin,
            @RequestParam(defaultValue = "PDF") String formato,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) {
        Integer sucursalEfectiva = resolverSucursal(idSucursal, jwt, authentication);
        log.info("Generando movimientos de inventario. sucursal={}, periodo={}..{}",
                sucursalEfectiva, fechaInicio, fechaFin);
        byte[] reporte = reporteService.generarMovimientosInventario(
                sucursalEfectiva, fechaInicio, fechaFin, formato);
        boolean esPdf = "PDF".equalsIgnoreCase(formato);
        String extension = esPdf ? "pdf" : "xlsx";
        return archivo(reporte, esPdf ? MediaType.APPLICATION_PDF : XLSX_MEDIA_TYPE,
                nombrePeriodo("movimientos_inventario", fechaInicio, fechaFin, extension), esPdf);
    }

    @Secured({"ROLE_ADMIN", "ROLE_INVENTARIO"})
    @GetMapping("/inventario/existencias")
    public ResponseEntity<byte[]> existencias(
            @RequestParam(required = false) Integer idSucursal,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) {
        Integer sucursalEfectiva = resolverSucursal(idSucursal, jwt, authentication);
        log.info("Generando existencias. sucursal={}", sucursalEfectiva);
        byte[] reporte = reporteService.generarExistencias(sucursalEfectiva);
        return archivo(reporte, XLSX_MEDIA_TYPE,
                "existencias_sucursal_" + sucursalEfectiva + ".xlsx", false);
    }

    @Secured({"ROLE_ADMIN", "ROLE_INVENTARIO"})
    @GetMapping("/inventario/bajo-stock")
    public ResponseEntity<byte[]> bajoStock(
            @RequestParam(required = false) Integer idSucursal,
            @RequestParam(required = false) Integer idCategoria,
            @RequestParam(defaultValue = "PDF") String formato,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) {
        Integer sucursalEfectiva = resolverSucursal(idSucursal, jwt, authentication);
        log.info("Generando productos bajo stock mínimo. sucursal={}, categoría={}, formato={}",
                sucursalEfectiva, idCategoria, formato);
        byte[] reporte = reporteService.generarBajoStock(sucursalEfectiva, idCategoria, formato);
        boolean esPdf = "PDF".equalsIgnoreCase(formato);
        String extension = esPdf ? "pdf" : "xlsx";
        return archivo(reporte, esPdf ? MediaType.APPLICATION_PDF : XLSX_MEDIA_TYPE,
                "productos_bajo_stock_sucursal_" + sucursalEfectiva + "." + extension, esPdf);
    }

    @Secured({"ROLE_ADMIN", "ROLE_INVENTARIO"})
    @GetMapping("/inventario/kardex")
    public ResponseEntity<byte[]> kardexProducto(
            @RequestParam(required = false) Integer idSucursal,
            @RequestParam Integer idProducto,
            @RequestParam String fechaInicio,
            @RequestParam String fechaFin,
            @RequestParam(defaultValue = "PDF") String formato,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) {
        Integer sucursalEfectiva = resolverSucursal(idSucursal, jwt, authentication);
        log.info("Generando kardex. sucursal={}, producto={}, formato={}, periodo={}..{}",
                sucursalEfectiva, idProducto, formato, fechaInicio, fechaFin);
        byte[] reporte = reporteService.generarKardexProducto(
                sucursalEfectiva, idProducto, fechaInicio, fechaFin, formato);
        boolean esPdf = "PDF".equalsIgnoreCase(formato);
        String extension = esPdf ? "pdf" : "xlsx";
        return archivo(reporte, esPdf ? MediaType.APPLICATION_PDF : XLSX_MEDIA_TYPE,
                nombrePeriodo("kardex_producto_" + idProducto, fechaInicio, fechaFin, extension), esPdf);
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/inventario/valorizacion")
    public ResponseEntity<byte[]> valorizacionInventario(
            @RequestParam Integer idSucursal,
            @RequestParam String fechaCorte,
            @RequestParam(defaultValue = "PDF") String formato) {
        log.info("Generando valorización de inventario. sucursal={}, corte={}, formato={}",
                idSucursal, fechaCorte, formato);
        byte[] reporte = reporteService.generarValorizacionInventario(idSucursal, fechaCorte, formato);
        boolean esPdf = "PDF".equalsIgnoreCase(formato);
        String extension = esPdf ? "pdf" : "xlsx";
        return archivo(reporte, esPdf ? MediaType.APPLICATION_PDF : XLSX_MEDIA_TYPE,
                "valorizacion_inventario_" + fechaCorte + "." + extension, esPdf);
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/proformas")
    public ResponseEntity<byte[]> proformas(
            @RequestParam(required = false) Integer idUsuario,
            @RequestParam(required = false) String fechaInicio,
            @RequestParam(required = false) String fechaFin,
            @RequestParam(defaultValue = "false") boolean todas) {
        log.info("Generando proformas. usuario={}, todas={}, periodo={}..{}",
                idUsuario, todas, fechaInicio, fechaFin);
        byte[] reporte = reporteService.generarProformas(
                idUsuario, fechaInicio, fechaFin, todas);
        String nombre = todas
                ? "proformas_historial.xlsx"
                : nombrePeriodo("proformas", fechaInicio, fechaFin, "xlsx");
        return archivo(reporte, XLSX_MEDIA_TYPE, nombre, false);
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/proformas/conversion")
    public ResponseEntity<byte[]> conversionProformas(
            @RequestParam Integer idSucursal,
            @RequestParam Integer idUsuario,
            @RequestParam String fechaInicio,
            @RequestParam String fechaFin,
            @RequestParam(defaultValue = "PDF") String formato) {
        log.info("Generando conversión de proformas. sucursal={}, usuario={}, formato={}, periodo={}..{}",
                idSucursal, idUsuario, formato, fechaInicio, fechaFin);
        byte[] reporte = reporteService.generarConversionProformas(
                idSucursal, idUsuario, fechaInicio, fechaFin, formato);
        boolean esPdf = "PDF".equalsIgnoreCase(formato);
        String extension = esPdf ? "pdf" : "xlsx";
        return archivo(reporte, esPdf ? MediaType.APPLICATION_PDF : XLSX_MEDIA_TYPE,
                nombrePeriodo("conversion_proformas", fechaInicio, fechaFin, extension), esPdf);
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/notas-credito/resumen")
    public ResponseEntity<byte[]> resumenNotasCredito(
            @RequestParam Integer idSucursal,
            @RequestParam String fechaInicio,
            @RequestParam String fechaFin,
            @RequestParam(required = false) String estado,
            @RequestParam(defaultValue = "PDF") String formato) {
        log.info("Generando resumen de notas de crédito. sucursal={}, estado={}, formato={}, periodo={}..{}",
                idSucursal, estado, formato, fechaInicio, fechaFin);
        byte[] reporte = reporteService.generarResumenNotasCredito(
                idSucursal, fechaInicio, fechaFin, estado, formato);
        boolean esPdf = "PDF".equalsIgnoreCase(formato);
        String extension = esPdf ? "pdf" : "xlsx";
        return archivo(reporte, esPdf ? MediaType.APPLICATION_PDF : XLSX_MEDIA_TYPE,
                nombrePeriodo("resumen_notas_credito", fechaInicio, fechaFin, extension), esPdf);
    }

    @Secured({"ROLE_ADMIN", "ROLE_INVENTARIO"})
    @GetMapping("/notas-credito/pendientes-despacho")
    public ResponseEntity<byte[]> pendientesDespacho(
            @RequestParam Integer idSucursal,
            @RequestParam String fechaInicio,
            @RequestParam String fechaFin,
            @RequestParam(required = false) Integer idCliente,
            @RequestParam(defaultValue = "PDF") String formato) {
        log.info("Generando pendientes de despacho. sucursal={}, cliente={}, formato={}, periodo={}..{}",
                idSucursal, idCliente, formato, fechaInicio, fechaFin);
        byte[] reporte = reporteService.generarPendientesDespacho(
                idSucursal, fechaInicio, fechaFin, idCliente, formato);
        boolean esPdf = "PDF".equalsIgnoreCase(formato);
        String extension = esPdf ? "pdf" : "xlsx";
        return archivo(reporte, esPdf ? MediaType.APPLICATION_PDF : XLSX_MEDIA_TYPE,
                nombrePeriodo("pendientes_despacho", fechaInicio, fechaFin, extension), esPdf);
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/compras")
    public ResponseEntity<byte[]> comprasPeriodo(
            @RequestParam(required = false) Integer idSucursal,
            @RequestParam(required = false) Integer idBodega,
            @RequestParam String fechaInicio,
            @RequestParam String fechaFin,
            @RequestParam(required = false) Integer idProveedor,
            @RequestParam(required = false) String estado,
            @RequestParam(defaultValue = "PDF") String formato) {
        log.info("Generando compras por período. sucursal={}, bodega={}, proveedor={}, estado={}, formato={}, periodo={}..{}",
                idSucursal, idBodega, idProveedor, estado, formato, fechaInicio, fechaFin);
        byte[] reporte = reporteService.generarComprasPeriodo(
                idSucursal, idBodega, fechaInicio, fechaFin, idProveedor, estado, formato);
        boolean esPdf = "PDF".equalsIgnoreCase(formato);
        String extension = esPdf ? "pdf" : "xlsx";
        return archivo(reporte, esPdf ? MediaType.APPLICATION_PDF : XLSX_MEDIA_TYPE,
                nombrePeriodo("compras_periodo", fechaInicio, fechaFin, extension), esPdf);
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/compras/proveedores-productos")
    public ResponseEntity<byte[]> comprasProveedorProducto(
            @RequestParam(required = false) Integer idSucursal,
            @RequestParam(required = false) Integer idBodega,
            @RequestParam String fechaInicio,
            @RequestParam String fechaFin,
            @RequestParam(required = false) Integer idProveedor) {
        log.info("Generando compras por proveedor o producto. sucursal={}, bodega={}, proveedor={}, periodo={}..{}",
                idSucursal, idBodega, idProveedor, fechaInicio, fechaFin);
        byte[] reporte = reporteService.generarComprasProveedorProducto(
                idSucursal, idBodega, fechaInicio, fechaFin, idProveedor);
        return archivo(reporte, XLSX_MEDIA_TYPE,
                nombrePeriodo("compras_proveedor_producto", fechaInicio, fechaFin, "xlsx"), false);
    }

    @Secured({"ROLE_ADMIN", "ROLE_BODEGA"})
    @GetMapping("/bodegas/existencias")
    public ResponseEntity<byte[]> existenciasBodega(
            @RequestParam Integer idBodega,
            @RequestParam(defaultValue = "PDF") String formato) {
        log.info("Generando existencias de bodega. bodega={}, formato={}", idBodega, formato);
        byte[] reporte = reporteService.generarExistenciasBodega(idBodega, formato);
        boolean esPdf = "PDF".equalsIgnoreCase(formato);
        String extension = esPdf ? "pdf" : "xlsx";
        return archivo(reporte, esPdf ? MediaType.APPLICATION_PDF : XLSX_MEDIA_TYPE,
                "existencias_bodega_" + idBodega + "." + extension, esPdf);
    }

    @Secured({"ROLE_ADMIN", "ROLE_BODEGA"})
    @GetMapping("/bodegas/movimientos")
    public ResponseEntity<byte[]> movimientosBodega(
            @RequestParam Integer idBodega,
            @RequestParam String fechaInicio,
            @RequestParam String fechaFin,
            @RequestParam(defaultValue = "PDF") String formato) {
        log.info("Generando movimientos de bodega. bodega={}, formato={}, periodo={}..{}",
                idBodega, formato, fechaInicio, fechaFin);
        byte[] reporte = reporteService.generarMovimientosBodega(idBodega, fechaInicio, fechaFin, formato);
        boolean esPdf = "PDF".equalsIgnoreCase(formato);
        String extension = esPdf ? "pdf" : "xlsx";
        return archivo(reporte, esPdf ? MediaType.APPLICATION_PDF : XLSX_MEDIA_TYPE,
                nombrePeriodo("movimientos_bodega_" + idBodega, fechaInicio, fechaFin, extension), esPdf);
    }

    @Secured({"ROLE_ADMIN", "ROLE_BODEGA"})
    @GetMapping("/bodegas/despachos")
    public ResponseEntity<byte[]> despachosBodega(
            @RequestParam(required = false) Integer idBodega,
            @RequestParam String fechaInicio,
            @RequestParam String fechaFin,
            @RequestParam(required = false) String estado,
            @RequestParam(defaultValue = "PDF") String formato) {
        log.info("Generando despachos de bodega. bodega={}, estado={}, formato={}, periodo={}..{}",
                idBodega, estado, formato, fechaInicio, fechaFin);
        byte[] reporte = reporteService.generarDespachosBodega(idBodega, fechaInicio, fechaFin, estado, formato);
        boolean esPdf = "PDF".equalsIgnoreCase(formato);
        String extension = esPdf ? "pdf" : "xlsx";
        return archivo(reporte, esPdf ? MediaType.APPLICATION_PDF : XLSX_MEDIA_TYPE,
                nombrePeriodo("despachos_bodega", fechaInicio, fechaFin, extension), esPdf);
    }

    private Integer resolverSucursal(Integer solicitada, Jwt jwt, Authentication authentication) {
        Integer asignada = obtenerSucursalJwt(jwt);
        boolean esAdmin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));

        if (esAdmin && solicitada != null) {
            return solicitada;
        }
        if (asignada == null) {
            throw new AccessDeniedException("El usuario no tiene una sucursal asignada.");
        }
        if (solicitada != null && !asignada.equals(solicitada)) {
            throw new AccessDeniedException("No tienes permiso para consultar otra sucursal.");
        }
        return asignada;
    }

    private Integer obtenerSucursalJwt(Jwt jwt) {
        if (jwt == null) {
            return null;
        }
        String claim = jwt.getClaimAsString("id_sucursal");
        if (claim == null || claim.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(claim);
        } catch (NumberFormatException exception) {
            throw new BadRequestException("La sucursal de la sesión no es válida.", exception);
        }
    }

    private ResponseEntity<byte[]> archivo(
            byte[] contenido,
            MediaType mediaType,
            String nombre,
            boolean inline) {
        String disposition = (inline ? "inline" : "attachment") + "; filename=\"" + nombre + "\"";
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        new String(disposition.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1))
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentLength(contenido.length)
                .body(contenido);
    }

    private String nombrePeriodo(String prefijo, String inicio, String fin, String extension) {
        return String.format("%s_%s_%s.%s", prefijo, inicio, fin, extension);
    }
}
