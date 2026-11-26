package xyz.pangosoft.dtodo.controller;

import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import xyz.pangosoft.dtodo.dto.DashboardPersonalDto;
import xyz.pangosoft.dtodo.dto.DashboardInventarioDto;
import xyz.pangosoft.dtodo.service.IDashboardService;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardApiController {
    private final IDashboardService dashboardService;

    /** El ámbito se obtiene de la sesión; no acepta identificadores de otros usuarios. */
    @Secured({ "ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_VENDEDOR" })
    @GetMapping("/personal")
    public DashboardPersonalDto personal(@RequestParam(required = false) Integer anio,
            @RequestParam(required = false) Integer mes) {
        LocalDate hoy = LocalDate.now();
        return dashboardService.personal(anio == null ? hoy.getYear() : anio, mes == null ? hoy.getMonthValue() : mes);
    }

    @Secured({ "ROLE_ADMIN", "ROLE_INVENTARIO" })
    @GetMapping("/inventario")
    public DashboardInventarioDto inventario() {
        return dashboardService.inventario();
    }
}
