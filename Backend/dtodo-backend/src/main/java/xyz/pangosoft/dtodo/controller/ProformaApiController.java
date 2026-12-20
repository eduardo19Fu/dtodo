package xyz.pangosoft.dtodo.controller;

import xyz.pangosoft.dtodo.service.IAmbitoVendedorService;
import xyz.pangosoft.dtodo.service.IDescuentoService;
import xyz.pangosoft.dtodo.service.IAutorizacionProformaService;
import xyz.pangosoft.dtodo.service.IPedidoService;
import xyz.pangosoft.dtodo.service.IProformaAuditoriaService;
import xyz.pangosoft.dtodo.service.IProformaMayoristaService;
import xyz.pangosoft.dtodo.dto.ProformaAuditoriaDto;
import xyz.pangosoft.dtodo.model.enums.AccionAuditoriaEnum;
import xyz.pangosoft.dtodo.model.enums.TipoProformaEnum;
import xyz.pangosoft.dtodo.dto.ProformaFechaDto;
import xyz.pangosoft.dtodo.dto.ProformaDto;
import xyz.pangosoft.dtodo.dto.UsuarioDto;
import xyz.pangosoft.dtodo.dto.DetalleDocumentoDto;
import xyz.pangosoft.dtodo.dto.DocumentoOrigenNotaDto;
import xyz.pangosoft.dtodo.dto.DocumentoRecienteNotaDto;
import xyz.pangosoft.dtodo.model.Proforma;
import xyz.pangosoft.dtodo.service.IEstadoService;
import xyz.pangosoft.dtodo.service.IProformaService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@CrossOrigin(value = {"http://localhost:4200", "https://dtodojalapa.xyz", "http://dtodojalapa.xyz"},
        exposedHeaders = {HttpHeaders.CONTENT_DISPOSITION})
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Slf4j
public class ProformaApiController {

    private final IProformaService proformaService;

    private final IEstadoService estadoService;

    private final IAmbitoVendedorService ambito;

    private final IDescuentoService descuentoService;

    private final IProformaMayoristaService proformaMayoristaService;

    private final IProformaAuditoriaService auditoriaService;

    private final IAutorizacionProformaService autorizacionService;

    private final IPedidoService pedidoService;

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO"})
    @GetMapping("/proformas")
    public ResponseEntity<List<Proforma>> index(){
        log.info("Retornando listado de Proformas registradas");
        return ResponseEntity.ok(proformaService.findAll());
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO", "ROLE_VENDEDOR"})
    @GetMapping("/proformas-dto/page/{page}")
    public ResponseEntity<Page<ProformaDto>> getListadoDto(
            @PathVariable("page") Integer page,
            @RequestParam("fechaIni") String fechaIni,
            @RequestParam("fechaFin") String fechaFin,
            @RequestParam(value = "idUsuario", required = false) Integer idUsuario,
            @RequestParam(value = "size", defaultValue = "5") Integer size,
            @RequestParam(value = "orden", defaultValue = "fecha") String orden,
            @RequestParam(value = "direccion", defaultValue = "desc") String direccion) {
        return ResponseEntity.ok(proformaService.findAllListadoDto(
                fechaIni, fechaFin, ambito.forzarUsuario(idUsuario), PageRequest.of(page, size, obtenerOrden(orden, direccion))));
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO", "ROLE_VENDEDOR"})
    @GetMapping("/proformas-dto/search/{page}")
    public ResponseEntity<Page<ProformaDto>> searchListadoDto(
            @PathVariable("page") Integer page,
            @RequestParam("fechaIni") String fechaIni,
            @RequestParam("fechaFin") String fechaFin,
            @RequestParam(value = "filtro", defaultValue = "") String filtro,
            @RequestParam(value = "idUsuario", required = false) Integer idUsuario,
            @RequestParam(value = "size", defaultValue = "5") Integer size,
            @RequestParam(value = "orden", defaultValue = "fecha") String orden,
            @RequestParam(value = "direccion", defaultValue = "desc") String direccion) {
        return ResponseEntity.ok(proformaService.searchListadoDto(
                fechaIni, fechaFin, filtro, ambito.forzarUsuario(idUsuario), PageRequest.of(page, size, obtenerOrden(orden, direccion))));
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO", "ROLE_VENDEDOR"})
    @GetMapping("/proformas-dto/ultimas/{page}")
    public ResponseEntity<Page<ProformaDto>> getUltimasListadoDto(
            @PathVariable("page") Integer page,
            @RequestParam(value = "filtro", defaultValue = "") String filtro,
            @RequestParam(value = "idUsuario", required = false) Integer idUsuario,
            @RequestParam(value = "size", defaultValue = "5") Integer size,
            @RequestParam(value = "orden", defaultValue = "fecha") String orden,
            @RequestParam(value = "direccion", defaultValue = "desc") String direccion) {
        return ResponseEntity.ok(proformaService.findUltimasListadoDto(
                filtro, ambito.forzarUsuario(idUsuario), PageRequest.of(page, size, obtenerOrden(orden, direccion))));
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_VENDEDOR"})
    @GetMapping("/proformas/cantidad-proformas")
    public ResponseEntity<Long> cantidadProformas(
            @RequestParam(value = "idUsuario", required = false) Integer idUsuario) {
        return ResponseEntity.ok(proformaService.totalProformas(ambito.forzarUsuario(idUsuario)));
    }

    private Sort obtenerOrden(String orden, String direccion) {
        Sort.Direction sentido = "desc".equalsIgnoreCase(direccion)
                ? Sort.Direction.DESC : Sort.Direction.ASC;
        switch (orden == null ? "" : orden.toLowerCase()) {
            case "numero": return Sort.by(sentido, "noProforma");
            case "cliente": return Sort.by(sentido, "cliente.nombre");
            case "vendedor": return Sort.by(sentido, "usuario.primerNombre", "usuario.apellido");
            case "usuario": return Sort.by(sentido, "usuario.usuario");
            case "total": return Sort.by(sentido, "total");
            case "estado": return Sort.by(sentido, "estado.estado");
            default: return Sort.by(sentido, "fechaEmision");
        }
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO", "ROLE_VENDEDOR"})
    @GetMapping("/proformas-dto/{idProforma}/detalle/{page}")
    public ResponseEntity<Page<DetalleDocumentoDto>> getDetalleDto(
            @PathVariable("idProforma") Long idProforma,
            @PathVariable("page") Integer page,
            @RequestParam(value = "size", defaultValue = "5") Integer size) {
        if (ambito.esVendedor()) {
            ambito.exigirProformaPropia(proformaService.findProforma(idProforma));
        }
        return ResponseEntity.ok(proformaService.findDetalleDto(idProforma, PageRequest.of(page, size)));
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO"})
    @GetMapping("/proformas-dto/nota-credito/origen/{noProforma}")
    public ResponseEntity<DocumentoOrigenNotaDto> getOrigenNotaDto(
            @PathVariable("noProforma") String noProforma) {
        return ResponseEntity.ok(proformaService.findOrigenNotaDto(noProforma));
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO"})
    @GetMapping("/proformas-dto/nota-credito/recientes")
    public ResponseEntity<List<DocumentoRecienteNotaDto>> getRecientesNotaDto(
            @RequestParam("idCliente") Integer idCliente,
            @RequestParam(value = "limite", defaultValue = "10") Integer limite) {
        return ResponseEntity.ok(proformaService.findRecientesParaNota(idCliente, limite));
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO", "ROLE_VENDEDOR"})
    @GetMapping("/proformas/{id}")
    public ResponseEntity<Proforma> findProforma(@PathVariable("id") Long id){
        log.info("Retornando Proforma registrada con ID: {}", id);
        Proforma proforma = proformaService.findProforma(id);
        ambito.exigirProformaPropia(proforma);
        return ResponseEntity.ok(proforma);
    }

    /**
     * Busca una Proforma por su número único.
     * Usado por el módulo de Notas de Crédito para localizar la proforma origen.
     *
     * @param noProforma número único asignado a la proforma
     * @return la Proforma encontrada o 404 si no existe
     */
    /** Historial de la proforma (quién la creó, editó, autorizó...); el vendedor solo el de las suyas. */
    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO", "ROLE_VENDEDOR"})
    @GetMapping("/proformas/{id}/auditoria")
    public ResponseEntity<List<ProformaAuditoriaDto>> auditoria(@PathVariable("id") Long id) {
        if (ambito.esVendedor()) {
            ambito.exigirProformaPropia(proformaService.findProforma(id));
        }
        return ResponseEntity.ok(auditoriaService.historial(id));
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO"})
    @GetMapping("/proformas/by-no-proforma/{noProforma}")
    public ResponseEntity<Proforma> findByNoProforma(@PathVariable("noProforma") String noProforma) {
        log.info("Retornando Proforma con número: {}", noProforma);
        return ResponseEntity.ok(proformaService.findByNoProforma(noProforma));
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO", "ROLE_VENDEDOR"})
    @PostMapping(value = "/proformas")
    public ResponseEntity<Proforma> create(@Valid @RequestBody Proforma proforma) {
        log.info("Registrando nueva proforma: {}", proforma.toString());
        ambito.prepararProforma(proforma);
        proformaMayoristaService.preparar(proforma);
        descuentoService.prepararLineas(proforma);
        proformaMayoristaService.evaluarAutorizacion(proforma);
        proformaMayoristaService.evaluarCredito(proforma);
        Proforma newProforma = proformaService.save(proforma, null);
        auditoriaService.registrar(newProforma.getIdProforma(), AccionAuditoriaEnum.CREACION, null,
                auditoriaService.resumen(newProforma));
        // Una cotización no es un pedido: no tiene etapa que registrar.
        pedidoService.registrarConfirmacion(newProforma);
        return ResponseEntity.status(HttpStatus.CREATED).body(newProforma);
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO", "ROLE_VENDEDOR"})
    @PutMapping(value = "/proformas/{id}")
    public ResponseEntity<Proforma> udpate(@Valid @RequestBody Proforma proforma, @PathVariable Long id,
            @RequestParam(value = "motivo", required = false) String motivo) {
        log.info("Actualizando proforma: {}", proforma.toString());
        Proforma existente = proformaService.findProforma(id);
        if (ambito.esVendedor()) {
            ambito.exigirProformaPropia(existente);
            ambito.exigirProformaSinFactura(existente);
        }
        ambito.prepararProforma(proforma);
        proformaMayoristaService.preparar(proforma);
        // Si es o no una cotización lo decide la creación y la conversión, nunca una edición.
        proforma.setEsCotizacion(existente.isEsCotizacion());

        // Una proforma mayorista se edita mientras no esté facturada, y siempre con motivo.
        boolean mayorista = proforma.getTipoProforma() == TipoProformaEnum.MAYORISTA
                || existente.getTipoProforma() == TipoProformaEnum.MAYORISTA;
        String motivoLimpio;
        if (mayorista && existente.isEsCotizacion()) {
            // Una cotización se corrige sin trámite: aún no compromete nada.
            motivoLimpio = auditoriaService.motivoOpcional(motivo);
        } else if (mayorista) {
            autorizacionService.exigirSinFactura(existente);
            pedidoService.exigirEditable(existente);
            motivoLimpio = auditoriaService.motivoObligatorio(motivo, "editar una proforma mayorista");
        } else {
            motivoLimpio = auditoriaService.motivoOpcional(motivo);
        }
        String antes = auditoriaService.resumen(existente);

        descuentoService.prepararLineas(proforma);
        proformaMayoristaService.evaluarAutorizacion(proforma);
        proformaMayoristaService.evaluarCredito(proforma);
        Proforma proformaUpdated = proformaService.save(proforma, id);
        auditoriaService.registrar(id, AccionAuditoriaEnum.MODIFICACION, motivoLimpio,
                "Antes: " + antes + "\nDespués: " + auditoriaService.resumen(proformaUpdated));
        pedidoService.reiniciarSiEditado(proformaUpdated, motivoLimpio);
        return ResponseEntity.status(HttpStatus.CREATED).body(proformaUpdated);
    }

    /**
     * Convierte una cotización en un pedido: el cliente confirmó. Desde ahí es una proforma mayorista normal (etapa
     * Confirmado, descuentos y crédito evaluados, vigencia desde hoy).
     */
    @Secured(value = {"ROLE_ADMIN", "ROLE_INVENTARIO", "ROLE_VENDEDOR"})
    @PostMapping(value = "/proformas/{id}/convertir-pedido")
    public ResponseEntity<Proforma> convertirEnPedido(@PathVariable Long id) {
        Proforma existente = proformaService.findProforma(id);
        if (ambito.esVendedor()) {
            ambito.exigirProformaPropia(existente);
        }
        Proforma convertida = proformaMayoristaService.convertirCotizacion(id);
        auditoriaService.registrar(id, AccionAuditoriaEnum.MODIFICACION, "Cotización convertida en pedido",
                "Pedido " + convertida.getNoProforma() + ". " + auditoriaService.resumen(convertida));
        pedidoService.registrarConfirmacion(convertida);
        return ResponseEntity.ok(convertida);
    }

    @Secured(value = "ROLE_ADMIN")
    @DeleteMapping(value = "/proformas/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable("id") Long id,
            @RequestParam(value = "motivo", required = false) String motivo) {
        log.info("Eliminando proforma con ID: {}", id);

        Map<String, Object> response = new HashMap<>();
        Proforma proforma = proformaService.findProforma(id);
        boolean mayorista = proforma.getTipoProforma() == TipoProformaEnum.MAYORISTA;
        String motivoLimpio = mayorista ? auditoriaService.motivoObligatorio(motivo, "anular una proforma mayorista")
                : auditoriaService.motivoOpcional(motivo);
        if (mayorista) {
            autorizacionService.exigirSinFactura(proforma);
            pedidoService.exigirEditable(proforma);
        }
        String resumen = auditoriaService.resumen(proforma);
        proformaService.delete(proforma);
        auditoriaService.registrar(id, AccionAuditoriaEnum.ANULACION, motivoLimpio,
                "Proforma " + proforma.getNoProforma() + ". " + resumen);
        response.put("mensaje", "¡Proforma ha sido eliminada con éxito!");
        return new ResponseEntity<Map<String, Object>>(response, HttpStatus.OK);
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO"})
    @GetMapping("/proformas/get-listado-sp/get")
    public ResponseEntity<List<Proforma>> getProformasPorFecha(@RequestParam(value = "date1", required = false) String fechaIni,
                                                               @RequestParam(value = "date2", required = false) String fechaFin)
    {
        List<Proforma> proformas = new ArrayList<>();
        proformas = proformaService.proformasPorFecha(fechaIni, fechaFin);
        return ResponseEntity.ok(proformas);
    }

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO"})
    @GetMapping("/proformas/get-listado-dto/get")
    public ResponseEntity<List<ProformaFechaDto>> getProformasPorFechaSp(@RequestParam(value = "date1", required = false) String fechaIni,
                                                                    @RequestParam(value = "date2", required = false) String fechaFin)
    {
        List<ProformaFechaDto> proformas = new ArrayList<>();
        proformas = proformaService.proformasPorFechaSp(fechaIni, fechaFin);
        return ResponseEntity.ok(proformas);
    }

    /**
     * metodos controlador que permiten devolver un pdf con la información solicitada por
     * los usuarios desde el frontend.
     * @param idproforma Valor de tipo entero que refencia el ID de la proforma que se desea generar.
     * */

    @Secured(value = {"ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_INVENTARIO", "ROLE_VENDEDOR"})
    @GetMapping("/proformas/generate/{id}")
    public ResponseEntity<byte[]> showProforma(@PathVariable("id") Long idproforma,
            @RequestParam(value = "copia", defaultValue = "CLIENTE") String copia) {
        long inicio = System.currentTimeMillis();
        log.info("Iniciando GET /api/proformas/generate/{}", idproforma);

        if (ambito.esVendedor()) {
            ambito.exigirProformaPropia(proformaService.findProforma(idproforma));
        }

        try {
            byte[] proformaPdf = proformaService.showProforma(idproforma, copia);
            log.info("Proforma PDF generada. idProforma={}, bytes={}, duracionMs={}",
                    idproforma, proformaPdf.length, System.currentTimeMillis() - inicio);
            return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).body(proformaPdf);
        } catch (RuntimeException e) {
            log.error("Fallo GET /api/proformas/generate/{}. duracionMs={}",
                    idproforma, System.currentTimeMillis() - inicio, e);
            throw e;
        }
    }

    @Secured(value = "ROLE_ADMIN")
    @GetMapping("/proformas/usuarios-exportacion")
    public ResponseEntity<List<UsuarioDto>> usuariosExportacion() {
        return ResponseEntity.ok(proformaService.findUsuariosExportacion());
    }

    @Secured(value = "ROLE_ADMIN")
    @GetMapping("/proformas/excel")
    public ResponseEntity<byte[]> generarProformasExcel(
            @RequestParam(value = "fechaIni", required = false) String fechaIni,
            @RequestParam(value = "fechaFin", required = false) String fechaFin,
            @RequestParam(value = "todas", defaultValue = "false") boolean todas,
            @RequestParam(value = "idUsuario", required = false) Integer idUsuario) {
        log.info("Generando reporte Excel de proformas. Todas: {}, usuario: {}", todas, idUsuario);
        byte[] reporte = proformaService.proformasExcel(fechaIni, fechaFin, todas, idUsuario);
        String nombreArchivo;
        if (todas) {
            nombreArchivo = idUsuario != null
                    ? String.format("proformas_usuario_%s_todas.xlsx", idUsuario)
                    : "proformas_todas.xlsx";
        } else {
            nombreArchivo = idUsuario != null
                    ? String.format("proformas_usuario_%s_%s_%s.xlsx", idUsuario, fechaIni, fechaFin)
                    : String.format("proformas_%s_%s.xlsx", fechaIni, fechaFin);
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + nombreArchivo)
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .contentLength(reporte.length)
                .body(reporte);
    }
}
