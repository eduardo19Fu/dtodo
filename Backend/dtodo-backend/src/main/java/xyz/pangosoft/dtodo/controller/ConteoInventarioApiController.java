package xyz.pangosoft.dtodo.controller;

import java.util.EnumSet;
import java.util.Set;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import xyz.pangosoft.dtodo.dto.AbrirConteoRequest;
import xyz.pangosoft.dtodo.dto.CapturaConteoRequest;
import xyz.pangosoft.dtodo.dto.ConteoDiferenciaDto;
import xyz.pangosoft.dtodo.dto.ConteoDto;
import xyz.pangosoft.dtodo.dto.ConteoLineaDto;
import xyz.pangosoft.dtodo.dto.ConteoResumenDto;
import xyz.pangosoft.dtodo.model.enums.EstadoConteoEnum;
import xyz.pangosoft.dtodo.model.enums.TipoUbicacionConteoEnum;
import xyz.pangosoft.dtodo.service.IConteoInventarioService;
import xyz.pangosoft.dtodo.util.Utils;

@RestController
@RequestMapping("/api/conteos")
@RequiredArgsConstructor
public class ConteoInventarioApiController {

    private final IConteoInventarioService service;

    @Secured({ "ROLE_ADMIN", "ROLE_INVENTARIO", "ROLE_BODEGA" })
    @GetMapping
    public ResponseEntity<Page<ConteoDto>> listado(
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "estado", required = false) EstadoConteoEnum estado,
            Authentication authentication) {
        return ResponseEntity.ok(service.findListado(tiposPermitidos(authentication), estado,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "idConteo"))));
    }

    @Secured({ "ROLE_ADMIN", "ROLE_INVENTARIO", "ROLE_BODEGA" })
    @GetMapping("/{id}")
    public ResponseEntity<ConteoDto> detalle(@PathVariable("id") Long id, Authentication authentication) {
        return ResponseEntity.ok(service.findById(id, tiposPermitidos(authentication)));
    }

    @Secured({ "ROLE_ADMIN", "ROLE_INVENTARIO", "ROLE_BODEGA" })
    @GetMapping("/{id}/lineas")
    public ResponseEntity<Page<ConteoLineaDto>> lineas(@PathVariable("id") Long id,
            @RequestParam(value = "vista", defaultValue = "PENDIENTES") String vista,
            @RequestParam(value = "filtro", defaultValue = "") String filtro,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            Authentication authentication) {
        return ResponseEntity.ok(service.findLineas(id, tiposPermitidos(authentication), vista, filtro,
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "producto.nombre"))));
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/{id}/diferencias")
    public ResponseEntity<Page<ConteoDiferenciaDto>> diferencias(@PathVariable("id") Long id,
            @RequestParam(value = "vista", defaultValue = "TODAS") String vista,
            @RequestParam(value = "filtro", defaultValue = "") String filtro,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size) {
        return ResponseEntity.ok(service.findDiferencias(id, vista, filtro,
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "producto.nombre"))));
    }

    @Secured("ROLE_ADMIN")
    @GetMapping("/{id}/resumen")
    public ResponseEntity<ConteoResumenDto> resumen(@PathVariable("id") Long id) {
        return ResponseEntity.ok(service.resumir(id));
    }

    @Secured("ROLE_ADMIN")
    @PostMapping
    public ResponseEntity<ConteoDto> abrir(@RequestBody AbrirConteoRequest request, @AuthenticationPrincipal Jwt jwt) {
        return new ResponseEntity<>(service.abrir(request, Utils.obtenerIdUsuario(jwt)), HttpStatus.CREATED);
    }

    @Secured({ "ROLE_ADMIN", "ROLE_INVENTARIO", "ROLE_BODEGA" })
    @PutMapping("/{id}/lineas")
    public ResponseEntity<ConteoLineaDto> capturar(@PathVariable("id") Long id,
            @RequestBody CapturaConteoRequest request, @AuthenticationPrincipal Jwt jwt, Authentication authentication) {
        return ResponseEntity.ok(service.capturar(id, request, tiposPermitidos(authentication), Utils.obtenerIdUsuario(jwt)));
    }

    @Secured("ROLE_ADMIN")
    @PostMapping("/{id}/revision")
    public ResponseEntity<ConteoDto> revision(@PathVariable("id") Long id) {
        return ResponseEntity.ok(service.enviarARevision(id));
    }

    @Secured("ROLE_ADMIN")
    @PostMapping("/{id}/reabrir")
    public ResponseEntity<ConteoDto> reabrir(@PathVariable("id") Long id) {
        return ResponseEntity.ok(service.reabrir(id));
    }

    @Secured("ROLE_ADMIN")
    @PostMapping("/{id}/anular")
    public ResponseEntity<ConteoDto> anular(@PathVariable("id") Long id, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(service.anular(id, Utils.obtenerIdUsuario(jwt)));
    }

    @Secured("ROLE_ADMIN")
    @PostMapping("/{id}/aprobar")
    public ResponseEntity<ConteoDto> aprobar(@PathVariable("id") Long id, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(service.aprobar(id, Utils.obtenerIdUsuario(jwt)));
    }

    /** Inventario cuenta en sucursales y bodega en bodegas; el administrador, en ambas. */
    private Set<TipoUbicacionConteoEnum> tiposPermitidos(Authentication authentication) {
        Set<TipoUbicacionConteoEnum> tipos = EnumSet.noneOf(TipoUbicacionConteoEnum.class);
        if (Utils.tieneRol(authentication, "ROLE_ADMIN") || Utils.tieneRol(authentication, "ROLE_INVENTARIO")) {
            tipos.add(TipoUbicacionConteoEnum.SUCURSAL);
        }
        if (Utils.tieneRol(authentication, "ROLE_ADMIN") || Utils.tieneRol(authentication, "ROLE_BODEGA")) {
            tipos.add(TipoUbicacionConteoEnum.BODEGA);
        }
        return tipos;
    }
}
