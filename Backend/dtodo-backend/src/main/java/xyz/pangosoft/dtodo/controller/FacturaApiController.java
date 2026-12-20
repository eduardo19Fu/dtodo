package xyz.pangosoft.dtodo.controller;

import xyz.pangosoft.dtodo.service.IAmbitoVendedorService;
import java.util.List;

import xyz.pangosoft.dtodo.model.Cliente;
import xyz.pangosoft.dtodo.model.Factura;
import xyz.pangosoft.dtodo.model.Proforma;
import xyz.pangosoft.dtodo.model.enums.AccionAuditoriaEnum;
import xyz.pangosoft.dtodo.service.IAutorizacionProformaService;
import xyz.pangosoft.dtodo.service.IProformaAuditoriaService;
import xyz.pangosoft.dtodo.service.IProformaService;
import xyz.pangosoft.dtodo.dto.FacturaDto;
import xyz.pangosoft.dtodo.dto.DetalleDocumentoDto;
import xyz.pangosoft.dtodo.dto.DocumentoOrigenNotaDto;
import xyz.pangosoft.dtodo.dto.DocumentoRecienteNotaDto;
import xyz.pangosoft.dtodo.service.IFacturaService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = {"/api"})
@RequiredArgsConstructor
@Slf4j
public class FacturaApiController {

    private final IFacturaService serviceFactura;

    private final IAmbitoVendedorService ambito;

    private final IAutorizacionProformaService autorizacionService;

    private final IProformaAuditoriaService auditoriaService;

    private final IProformaService proformaService;

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR"})
    @GetMapping(value = "/facturas")
    public ResponseEntity<List<Factura>> index() {
        log.info("********** Buscando listado de facturas **********");
        return ResponseEntity.ok(serviceFactura.findAll());
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR"})
    @GetMapping(value = "/facturas/page/{page}")
    public ResponseEntity<Page<Factura>> index(@PathVariable("page") Integer page) {
        log.info("********** Buscando listado de facturas de pagina {} **********", page);
        return ResponseEntity.ok(serviceFactura.findAll(PageRequest.of(page, 5)));
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR"})
    @GetMapping(value = "/facturas-dto/page/{page}")
    public ResponseEntity<Page<FacturaDto>> getListadoDto(
            @PathVariable("page") Integer page,
            @RequestParam("fechaIni") String fechaIni,
            @RequestParam("fechaFin") String fechaFin,
            @RequestParam(value = "idUsuario", required = false) Integer idUsuario,
            @RequestParam(value = "size", defaultValue = "5") Integer size,
            @RequestParam(value = "orden", defaultValue = "fecha") String orden,
            @RequestParam(value = "direccion", defaultValue = "desc") String direccion) {
        return ResponseEntity.ok(serviceFactura.findAllListadoDto(
                fechaIni, fechaFin, idUsuario, PageRequest.of(page, size, obtenerOrden(orden, direccion))));
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR"})
    @GetMapping(value = "/facturas-dto/search/{page}")
    public ResponseEntity<Page<FacturaDto>> searchListadoDto(
            @PathVariable("page") Integer page,
            @RequestParam("fechaIni") String fechaIni,
            @RequestParam("fechaFin") String fechaFin,
            @RequestParam(value = "filtro", defaultValue = "") String filtro,
            @RequestParam(value = "idUsuario", required = false) Integer idUsuario,
            @RequestParam(value = "size", defaultValue = "5") Integer size,
            @RequestParam(value = "orden", defaultValue = "fecha") String orden,
            @RequestParam(value = "direccion", defaultValue = "desc") String direccion) {
        return ResponseEntity.ok(serviceFactura.searchListadoDto(
                fechaIni, fechaFin, filtro, idUsuario, PageRequest.of(page, size, obtenerOrden(orden, direccion))));
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR"})
    @GetMapping(value = "/facturas-dto/ultimas/{page}")
    public ResponseEntity<Page<FacturaDto>> getUltimasListadoDto(
            @PathVariable("page") Integer page,
            @RequestParam(value = "filtro", defaultValue = "") String filtro,
            @RequestParam(value = "idUsuario", required = false) Integer idUsuario,
            @RequestParam(value = "size", defaultValue = "5") Integer size,
            @RequestParam(value = "orden", defaultValue = "fecha") String orden,
            @RequestParam(value = "direccion", defaultValue = "desc") String direccion) {
        return ResponseEntity.ok(serviceFactura.findUltimasListadoDto(
                filtro, idUsuario, PageRequest.of(page, size, obtenerOrden(orden, direccion))));
    }

    private Sort obtenerOrden(String orden, String direccion) {
        Sort.Direction sentido = "desc".equalsIgnoreCase(direccion)
                ? Sort.Direction.DESC : Sort.Direction.ASC;
        switch (orden == null ? "" : orden.toLowerCase()) {
            case "numero": return Sort.by(sentido, "noFactura");
            case "serie": return Sort.by(sentido, "serie");
            case "cliente": return Sort.by(sentido, "cliente.nombre");
            case "vendedor": return Sort.by(sentido, "usuario.primerNombre", "usuario.apellido");
            case "usuario": return Sort.by(sentido, "usuario.usuario");
            case "total": return Sort.by(sentido, "total");
            case "estado": return Sort.by(sentido, "estado.estado");
            default: return Sort.by(sentido, "fecha");
        }
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO"})
    @GetMapping(value = "/facturas-dto/{idFactura}/detalle/{page}")
    public ResponseEntity<Page<DetalleDocumentoDto>> getDetalleDto(
            @PathVariable("idFactura") Long idFactura,
            @PathVariable("page") Integer page,
            @RequestParam(value = "size", defaultValue = "5") Integer size) {
        return ResponseEntity.ok(serviceFactura.findDetalleDto(idFactura, PageRequest.of(page, size)));
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO"})
    @GetMapping(value = "/facturas-dto/nota-credito/origen")
    public ResponseEntity<DocumentoOrigenNotaDto> getOrigenNotaDto(
            @RequestParam("correlativo") String correlativo,
            @RequestParam("serie") String serie) {
        return ResponseEntity.ok(serviceFactura.findOrigenNotaDto(correlativo, serie));
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO"})
    @GetMapping(value = "/facturas-dto/nota-credito/recientes")
    public ResponseEntity<List<DocumentoRecienteNotaDto>> getRecientesNotaDto(
            @RequestParam("idCliente") Integer idCliente,
            @RequestParam(value = "limite", defaultValue = "10") Integer limite) {
        return ResponseEntity.ok(serviceFactura.findRecientesParaNota(idCliente, limite));
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR"})
    @GetMapping(value = "/facturas/cantidad-ventas")
    public ResponseEntity<Integer> cantidadVentas(
            @RequestParam(value = "idUsuario", required = false) Integer idUsuario) {
        return ResponseEntity.ok(serviceFactura.totalVentas(idUsuario));
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR"})
    @GetMapping(value = "/facturas/factura/{id}")
    public ResponseEntity<Factura> getFactura(@PathVariable("id") Long idfactura) {
        log.info("Buscando Factura con ID: {}", idfactura);
        return ResponseEntity.ok(serviceFactura.findFactura(idfactura));
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR"})
    @GetMapping(value = "/facturas/get-by-fecha")
    public ResponseEntity<List<Factura>> getFacturasPorFecha(@RequestParam("fechaIni") String fechaIni, @RequestParam("fechaFin") String fechaFin) {
        log.info("Buscando Facturas en las fechas comprandidas entre: {} y {}", fechaIni, fechaFin);
        return ResponseEntity.ok(serviceFactura.facturasPorFecha(fechaIni, fechaFin));
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR"})
    @GetMapping("/facturas/get-listado-sp/get")
    public ResponseEntity<List<Factura>> getFacturasSP(@RequestParam(required = false) String fechaIni,
                                           @RequestParam(required = false) String fechaFin) {
        log.info("Buscando Facturas en las fechas comprandidas entre: {} y {}", fechaIni, fechaFin);
        return ResponseEntity.ok(serviceFactura.facturasPorFecha(fechaIni, fechaFin));
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR"})
    @GetMapping("/facturas/get-by-correlativo/{correlativo}")
    public ResponseEntity<Factura> buscarCorrelativo(@PathVariable("correlativo") Long correlativo) {
        log.info("Buscando factura por correlativo");
        return ResponseEntity.ok(serviceFactura.findFacturaCorrelativo(correlativo));
    }

    // Consumido por el flujo de creación de Notas de Crédito con origen FACTURA,
    // disponible para todos los roles operativos.
    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO"})
    @GetMapping("/facturas/get-by-correlativo-sat")
    public ResponseEntity<Factura> buscarPorCorrelativoSat(
            @RequestParam("correlativo") String correlativo,
            @RequestParam("serie") String serie) {
        log.info("Buscando factura por correlativo SAT: {} y serie SAT: {}", correlativo, serie);
        return ResponseEntity.ok(serviceFactura.findFacturaByCorrelativoSatAndSerieSat(correlativo, serie));
    }

    /**
     * Si la factura se emitió a un cliente distinto del de su proforma, queda en el historial de la proforma.
     * La factura ya está certificada: un fallo al auditar se registra pero no debe ocultar que se emitió.
     */
    private void registrarCambioDeCliente(Factura factura) {
        try {
            if (factura.getIdProformaOrigen() == null || factura.getCliente() == null) {
                return;
            }
            Proforma proforma = proformaService.findProforma(factura.getIdProformaOrigen());
            Cliente deProforma = proforma == null ? null : proforma.getCliente();
            if (deProforma == null || deProforma.getIdCliente() == null
                    || deProforma.getIdCliente().equals(factura.getCliente().getIdCliente())) {
                return;
            }
            auditoriaService.registrar(proforma.getIdProforma(), AccionAuditoriaEnum.CAMBIO_CLIENTE_FACTURA, null,
                    "La proforma es de " + deProforma.getNombre() + " y la factura "
                            + (factura.getSerie() == null ? "" : factura.getSerie() + "-") + factura.getNoFactura()
                            + " se emitió a " + factura.getCliente().getNombre() + " (NIT " + factura.getCliente().getNit() + ").");
        } catch (RuntimeException e) {
            log.error("No se pudo auditar el cambio de cliente de la factura {}", factura.getNoFactura(), e);
        }
    }

    /**** Nuevas Implementaciones de creación de factura y anulación *****/
    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO", "ROLE_VENDEDOR"})
    @PostMapping(value = "/facturas/createV2")
    public ResponseEntity<Factura> createV2(@RequestBody Factura factura) {
        log.info("********** Registrar Factura Versión 2 **********");
        ambito.prepararFactura(factura);
        autorizacionService.exigirFacturable(factura.getIdProformaOrigen());
        Factura facturaCreated = serviceFactura.facturaFel(factura);
        registrarCambioDeCliente(factura);
        return ResponseEntity.status(HttpStatus.CREATED).body(facturaCreated);
    }

    // Anular una factura es exclusivo del administrador.
    @Secured(value = {"ROLE_ADMIN"})
    @PutMapping(value = "/facturas/cancelV2/{idusuario}")
    public ResponseEntity<Object> cancelV2(@RequestBody Factura factura, @PathVariable("idusuario") Integer idusuario) {
        log.info("********** Anulando Factura {} Versión 2 **********", factura.getCertificacionSat());
        Factura voidFactura = serviceFactura.anularFacturaFel(factura.getIdFactura(), idusuario);
        return ResponseEntity.status(HttpStatus.CREATED).body(voidFactura);
    }

    // CONTROLADOR VENTAS DIARIAS
    @Secured(value = {"ROLE_ADMIN"})
    @GetMapping(value = "/facturas/daily-sales")
    public ResponseEntity<byte[]> dailySales(
            @RequestParam("sucursal") Integer sucursal,
            @RequestParam("usuario") Integer usuario,
            @RequestParam("fechaInicio") String fechaInicio,
            @RequestParam("fechaFin") String fechaFin) {
        byte[] bytesDailySalesReport = serviceFactura.resportDailySales(sucursal, usuario, fechaInicio, fechaFin);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).body(bytesDailySalesReport);
    }

    @Secured(value = {"ROLE_ADMIN"})
    @GetMapping(value = "/facturas/general-policy")
    public ResponseEntity<byte[]> generalPolicy(
            @RequestParam("sucursal") Integer sucursal,
            @RequestParam("fechaInicio") String fechaInicio,
            @RequestParam("fechaFin") String fechaFin) {
        byte[] report = serviceFactura.reportGeneralPolicy(sucursal, fechaInicio, fechaFin);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).body(report);
    }
}
