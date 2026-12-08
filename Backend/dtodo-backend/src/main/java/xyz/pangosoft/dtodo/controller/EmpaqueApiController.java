package xyz.pangosoft.dtodo.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import java.nio.charset.StandardCharsets;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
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

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import xyz.pangosoft.dtodo.dto.AgregarBultoDto;
import xyz.pangosoft.dtodo.dto.EmpaqueDto;
import xyz.pangosoft.dtodo.dto.GuardarEmpaqueDto;
import xyz.pangosoft.dtodo.dto.NoDespachadoDto;
import xyz.pangosoft.dtodo.service.IEmpaqueService;
import xyz.pangosoft.dtodo.service.impl.ReporteNoDespachadosService;

/** Empaque digital de los pedidos mayoristas: bodega cuenta lo que empaca, lo cierra y el administrador puede reabrirlo. */
@CrossOrigin(origins = { "http://localhost:4200", "https://dtodojalapa.xyz" })
@RestController
@RequestMapping("/api/empaques")
@RequiredArgsConstructor
@Slf4j
public class EmpaqueApiController {

    private final IEmpaqueService empaqueService;
    private final ReporteNoDespachadosService reporteNoDespachados;

    @Secured({ "ROLE_ADMIN", "ROLE_BODEGA" })
    @PostMapping("/pedido/{idProforma}/abrir")
    public ResponseEntity<EmpaqueDto> abrir(@PathVariable Long idProforma) {
        log.info("Abriendo el empaque del pedido {}", idProforma);
        return ResponseEntity.ok(empaqueService.abrir(idProforma));
    }

    @Secured({ "ROLE_ADMIN", "ROLE_BODEGA" })
    @GetMapping("/pedido/{idProforma}")
    public ResponseEntity<EmpaqueDto> delPedido(@PathVariable Long idProforma) {
        EmpaqueDto empaque = empaqueService.delPedido(idProforma);
        return empaque == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(empaque);
    }

    @Secured({ "ROLE_ADMIN", "ROLE_BODEGA" })
    @PutMapping("/{idEmpaque}")
    public ResponseEntity<EmpaqueDto> guardar(@PathVariable Long idEmpaque, @RequestBody GuardarEmpaqueDto cuenta) {
        return ResponseEntity.ok(empaqueService.guardar(idEmpaque, cuenta));
    }

    @Secured({ "ROLE_ADMIN", "ROLE_BODEGA" })
    @PutMapping("/{idEmpaque}/cajas")
    public ResponseEntity<EmpaqueDto> fijarCajas(@PathVariable Long idEmpaque, @RequestBody Map<String, Integer> cuerpo) {
        return ResponseEntity.ok(empaqueService.fijarCajas(idEmpaque, cuerpo.get("cajas")));
    }

    @Secured({ "ROLE_ADMIN", "ROLE_BODEGA" })
    @PostMapping("/{idEmpaque}/bulto/agregar")
    public ResponseEntity<EmpaqueDto> agregarAlBulto(@PathVariable Long idEmpaque, @RequestBody AgregarBultoDto solicitud) {
        return ResponseEntity.ok(empaqueService.agregarAlBulto(idEmpaque, solicitud));
    }

    @Secured({ "ROLE_ADMIN", "ROLE_BODEGA" })
    @PutMapping("/{idEmpaque}/bulto/{idBulto}/linea")
    public ResponseEntity<EmpaqueDto> fijarEnBulto(@PathVariable Long idEmpaque, @PathVariable Long idBulto,
            @RequestBody AgregarBultoDto solicitud) {
        return ResponseEntity.ok(empaqueService.fijarEnBulto(idEmpaque, idBulto, solicitud));
    }

    @Secured({ "ROLE_ADMIN", "ROLE_BODEGA" })
    @PostMapping("/{idEmpaque}/bulto/cerrar")
    public ResponseEntity<EmpaqueDto> cerrarBulto(@PathVariable Long idEmpaque) {
        log.info("Cerrando el bulto abierto del empaque {}", idEmpaque);
        return ResponseEntity.ok(empaqueService.cerrarBulto(idEmpaque));
    }

    @Secured({ "ROLE_ADMIN", "ROLE_BODEGA" })
    @DeleteMapping("/{idEmpaque}/bulto/{idBulto}")
    public ResponseEntity<EmpaqueDto> eliminarBulto(@PathVariable Long idEmpaque, @PathVariable Long idBulto) {
        log.info("Deshaciendo el bulto {} del empaque {}", idBulto, idEmpaque);
        return ResponseEntity.ok(empaqueService.eliminarBulto(idEmpaque, idBulto));
    }

    @Secured({ "ROLE_ADMIN", "ROLE_BODEGA" })
    @PostMapping("/{idEmpaque}/cerrar")
    public ResponseEntity<EmpaqueDto> cerrar(@PathVariable Long idEmpaque, @RequestBody GuardarEmpaqueDto cuenta) {
        log.info("Cerrando el empaque {}", idEmpaque);
        return ResponseEntity.ok(empaqueService.cerrar(idEmpaque, cuenta));
    }

    @Secured("ROLE_ADMIN")
    @PostMapping("/{idEmpaque}/reabrir")
    public ResponseEntity<EmpaqueDto> reabrir(@PathVariable Long idEmpaque, @RequestBody Map<String, String> cuerpo) {
        log.info("Reabriendo el empaque {}", idEmpaque);
        return ResponseEntity.ok(empaqueService.reabrir(idEmpaque, cuerpo.get("motivo")));
    }

    @Secured({ "ROLE_ADMIN", "ROLE_BODEGA" })
    @GetMapping("/no-despachados")
    public ResponseEntity<List<NoDespachadoDto>> noDespachados(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Integer idCliente, @RequestParam(required = false) Integer idSucursal) {
        return ResponseEntity.ok(empaqueService.noDespachados(desde, hasta, idCliente, idSucursal));
    }

    @Secured({ "ROLE_ADMIN", "ROLE_BODEGA" })
    @GetMapping("/no-despachados/reporte")
    public ResponseEntity<byte[]> reporteNoDespachados(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Integer idCliente, @RequestParam(required = false) Integer idSucursal,
            @RequestParam(defaultValue = "PDF") String formato) {
        byte[] contenido = reporteNoDespachados.generar(desde, hasta, idCliente, idSucursal, formato);
        boolean esPdf = !"XLSX".equalsIgnoreCase(formato);
        String disposition = (esPdf ? "inline" : "attachment") + "; filename=\"no_despachados" + (esPdf ? ".pdf" : ".xlsx") + "\"";
        return ResponseEntity.ok()
                .contentType(esPdf ? MediaType.APPLICATION_PDF
                        : MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        new String(disposition.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1))
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentLength(contenido.length)
                .body(contenido);
    }
}
