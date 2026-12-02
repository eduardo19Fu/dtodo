package xyz.pangosoft.dtodo.controller;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.CrossOrigin;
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
import xyz.pangosoft.dtodo.dto.ColaboradorTiendaDto;
import xyz.pangosoft.dtodo.dto.ComisionTiendaDto;
import xyz.pangosoft.dtodo.dto.ConfigComisionTiendaDto;
import xyz.pangosoft.dtodo.service.IComisionTiendaService;
import xyz.pangosoft.dtodo.service.impl.ReporteComisionTiendaService;

/** Comisión por venta en tienda: colaboradores, porcentaje, avance y liquidación por trimestre. Solo el administrador. */
@CrossOrigin(origins = { "http://localhost:4200", "https://dtodojalapa.xyz" })
@RestController
@RequestMapping("/api/comisiones-tienda")
@RequiredArgsConstructor
@Slf4j
public class ComisionTiendaApiController {

    private final IComisionTiendaService comisionTiendaService;
    private final ReporteComisionTiendaService reporteService;

    @Secured("ROLE_ADMIN")
    @GetMapping("/avance")
    public ResponseEntity<ComisionTiendaDto> avance(@RequestParam int anio, @RequestParam int trimestre) {
        return ResponseEntity.ok(comisionTiendaService.avance(anio, trimestre));
    }

    @Secured("ROLE_ADMIN")
    @PostMapping("/liquidar")
    public ResponseEntity<ComisionTiendaDto> liquidar(@RequestParam int anio, @RequestParam int trimestre) {
        log.info("Liquidando la comisión de tienda del trimestre {} de {}", trimestre, anio);
        return ResponseEntity.ok(comisionTiendaService.liquidar(anio, trimestre));
    }

    @Secured("ROLE_ADMIN")
    @PostMapping("/deshacer")
    public ResponseEntity<ComisionTiendaDto> deshacer(@RequestParam int anio, @RequestParam int trimestre,
            @RequestBody Map<String, String> cuerpo) {
        log.info("Reabriendo la comisión de tienda del trimestre {} de {}", trimestre, anio);
        return ResponseEntity.ok(comisionTiendaService.deshacer(anio, trimestre, cuerpo.get("motivo")));
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/configuracion")
    public ResponseEntity<ConfigComisionTiendaDto> configuracion() {
        return ResponseEntity.ok(comisionTiendaService.configuracion());
    }

    @Secured("ROLE_ADMIN")
    @PutMapping("/configuracion")
    public ResponseEntity<ConfigComisionTiendaDto> guardarPorcentaje(@RequestBody Map<String, Object> cuerpo) {
        Object porcentaje = cuerpo.get("porcentaje");
        Object motivo = cuerpo.get("motivo");
        log.info("Cambiando el porcentaje de la comisión de tienda a {}", porcentaje);
        return ResponseEntity.ok(comisionTiendaService.guardarPorcentaje(
                porcentaje == null ? null : new BigDecimal(porcentaje.toString()), motivo == null ? null : motivo.toString()));
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/colaboradores")
    public ResponseEntity<List<ColaboradorTiendaDto>> colaboradores() {
        return ResponseEntity.ok(comisionTiendaService.colaboradores());
    }

    @Secured("ROLE_ADMIN")
    @PutMapping("/colaboradores/{idUsuario}")
    public ResponseEntity<ColaboradorTiendaDto> marcar(@PathVariable int idUsuario, @RequestParam boolean activo) {
        log.info("Comisión de tienda del usuario {}: {}", idUsuario, activo ? "activada" : "desactivada");
        return ResponseEntity.ok(comisionTiendaService.marcarColaborador(idUsuario, activo));
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/reporte")
    public ResponseEntity<byte[]> reporte(@RequestParam int anio, @RequestParam int trimestre,
            @RequestParam(defaultValue = "PDF") String formato) {
        byte[] contenido = reporteService.trimestre(anio, trimestre, formato);
        boolean esPdf = !"XLSX".equalsIgnoreCase(formato);
        String disposition = (esPdf ? "inline" : "attachment") + "; filename=\"comision_tienda_" + anio + "_T" + trimestre
                + (esPdf ? ".pdf" : ".xlsx") + "\"";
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
