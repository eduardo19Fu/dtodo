package xyz.pangosoft.dtodo.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import xyz.pangosoft.dtodo.dto.ActividadDashboardDto;
import xyz.pangosoft.dtodo.dto.DashboardInventarioDto;
import xyz.pangosoft.dtodo.dto.DashboardPersonalDto;
import xyz.pangosoft.dtodo.model.Sucursal;
import xyz.pangosoft.dtodo.model.Usuario;
import xyz.pangosoft.dtodo.repository.IFacturaRepository;
import xyz.pangosoft.dtodo.repository.IInventarioSucursalRepository;
import xyz.pangosoft.dtodo.repository.IProformaRepository;
import xyz.pangosoft.dtodo.service.IUsuarioService;

class DashboardServiceImplTest {
    private final IFacturaRepository facturas = mock(IFacturaRepository.class);
    private final IProformaRepository proformas = mock(IProformaRepository.class);
    private final IInventarioSucursalRepository stock = mock(IInventarioSucursalRepository.class);
    private final IUsuarioService usuarios = mock(IUsuarioService.class);
    private final DashboardServiceImpl service = new DashboardServiceImpl(facturas, proformas, stock, usuarios);
    private final int anio = LocalDate.now().getYear() - 1;

    private void sesion(String... roles) {
        Jwt jwt = Jwt.withTokenValue("prueba").header("alg", "none").claim("id_usuario", "7").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,
                java.util.Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList()));
    }

    @AfterEach
    void limpiar() { SecurityContextHolder.clearContext(); }

    private void datos() {
        when(facturas.actividadDashboard(eq(7), any(), any())).thenReturn(List.of(
                new ActividadDashboardDto(2, 2L, new BigDecimal("100.10")),
                new ActividadDashboardDto(3, 1L, new BigDecimal("0.20"))));
        when(proformas.actividadDashboard(eq(7), any(), any())).thenReturn(List.of());
        when(facturas.findAllListadoDto(any(), any(), eq(7), any(Pageable.class))).thenReturn(Page.empty());
        when(proformas.findAllListadoDto(any(), any(), eq(7), any(Pageable.class))).thenReturn(Page.empty());
    }

    @Test
    void cobradorConsultaExclusivamenteSuIdYAcumulaImportesExactos() {
        sesion("ROLE_COBRADOR");
        datos();
        DashboardPersonalDto dto = service.personal(anio, 11);
        assertEquals(3, dto.getVentas().getCantidad());
        assertEquals(new BigDecimal("100.30"), dto.getVentas().getTotal());
        assertEquals(0, dto.getProformas().getCantidad());
        verify(facturas).actividadDashboard(eq(7), any(), any());
        verify(proformas).findAllListadoDto(any(), any(), eq(7), argThat(p -> p.getPageSize() == 5));
        verifyNoInteractions(stock, usuarios);
    }

    @Test
    void vendedorNoConsultaNiDevuelveVentasAunqueTengaOtrosRolesOperativos() {
        sesion("ROLE_VENDEDOR", "ROLE_BODEGA");
        datos();
        assertNull(service.personal(anio, 11).getVentas());
        verifyNoInteractions(facturas);
        verify(proformas).actividadDashboard(eq(7), any(), any());
    }

    @Test
    void rolesSinAccesoPersonalYTokensSinIdentidadNoConsultanRepositorios() {
        for (String rol : List.of("ROLE_INVENTARIO", "ROLE_BODEGA", "ROLE_REPARTIDOR", "ROLE_OTRO")) {
            sesion(rol);
            assertThrows(AccessDeniedException.class, () -> service.personal(anio, 11));
        }
        SecurityContextHolder.clearContext();
        assertThrows(AccessDeniedException.class, () -> service.personal(anio, 11));
        verifyNoInteractions(facturas, proformas, stock, usuarios);
    }

    @Test
    void rechazaPeriodosInvalidosSinConsultarDocumentos() {
        sesion("ROLE_COBRADOR");
        assertThrows(RuntimeException.class, () -> service.personal(2019, 1));
        assertThrows(RuntimeException.class, () -> service.personal(anio, 13));
        assertThrows(RuntimeException.class, () -> service.personal(anio + 3, 1));
        verifyNoInteractions(facturas, proformas);
    }

    @Test
    void inventarioUsaLaSucursalDelUsuarioYNoRecibeDatosComerciales() {
        sesion("ROLE_INVENTARIO");
        when(usuarios.findById(7)).thenReturn(Usuario.builder().sucursal(Sucursal.builder().idSucursal(3).build()).build());
        when(stock.resumenDashboard(3)).thenReturn(new DashboardInventarioDto(0L, null, null));
        when(stock.findListado(eq(3), eq(""), any())).thenReturn(Page.empty());
        DashboardInventarioDto dto = service.inventario();
        assertEquals(0L, dto.getSinExistencia());
        assertEquals(0L, dto.getBajoMinimo());
        verify(stock).findListado(eq(3), eq(""), argThat(p -> p.getPageSize() == 5));
        verifyNoInteractions(facturas, proformas);
    }

    @Test
    void cobradorNoTieneResumenDeInventarioYSinSucursalNoSeUsaUnaSucursalPorDefecto() {
        sesion("ROLE_COBRADOR");
        assertThrows(AccessDeniedException.class, () -> service.inventario());
        sesion("ROLE_INVENTARIO");
        when(usuarios.findById(7)).thenReturn(new Usuario());
        assertThrows(AccessDeniedException.class, () -> service.inventario());
        verifyNoInteractions(stock);
    }
}
