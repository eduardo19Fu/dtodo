package xyz.pangosoft.dtodo.controller;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import xyz.pangosoft.dtodo.dto.BultoDto;
import xyz.pangosoft.dtodo.dto.ClienteEmpacadoDto;
import xyz.pangosoft.dtodo.service.IBultoService;

/** Bultos del empaque digital: repasar los de los pedidos empacados e imprimir su etiqueta. Bodega y administrador. */
@CrossOrigin(origins = { "http://localhost:4200", "https://dtodojalapa.xyz" })
@RestController
@RequestMapping("/api/bultos")
@RequiredArgsConstructor
@Slf4j
public class BultoApiController {

    private final IBultoService bultoService;

    @Secured({ "ROLE_ADMIN", "ROLE_BODEGA" })
    @GetMapping("/clientes")
    public ResponseEntity<List<ClienteEmpacadoDto>> clientes() {
        return ResponseEntity.ok(bultoService.clientes());
    }

    @Secured({ "ROLE_ADMIN", "ROLE_BODEGA" })
    @GetMapping("/cliente/{idCliente}")
    public ResponseEntity<List<BultoDto>> delCliente(@PathVariable Integer idCliente) {
        return ResponseEntity.ok(bultoService.delCliente(idCliente));
    }

    @Secured({ "ROLE_ADMIN", "ROLE_BODEGA" })
    @GetMapping("/pedido/{idProforma}")
    public ResponseEntity<List<BultoDto>> delPedido(@PathVariable Long idProforma) {
        return ResponseEntity.ok(bultoService.delPedido(idProforma));
    }

    @Secured({ "ROLE_ADMIN", "ROLE_BODEGA" })
    @GetMapping("/{idBulto}/etiqueta")
    public ResponseEntity<byte[]> etiqueta(@PathVariable Long idBulto) {
        byte[] contenido = bultoService.etiqueta(idBulto);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"etiqueta_bulto_" + idBulto + ".pdf\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store").contentLength(contenido.length).body(contenido);
    }
}
