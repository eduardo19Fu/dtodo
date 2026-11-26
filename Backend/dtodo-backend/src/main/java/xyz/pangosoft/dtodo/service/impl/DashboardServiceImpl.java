package xyz.pangosoft.dtodo.service.impl;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import xyz.pangosoft.dtodo.dto.ActividadDashboardDto;
import xyz.pangosoft.dtodo.dto.DashboardInventarioDto;
import xyz.pangosoft.dtodo.dto.DashboardPersonalDto;
import xyz.pangosoft.dtodo.dto.DashboardPersonalDto.Documento;
import xyz.pangosoft.dtodo.dto.DashboardPersonalDto.Resumen;
import xyz.pangosoft.dtodo.model.Usuario;
import xyz.pangosoft.dtodo.repository.IFacturaRepository;
import xyz.pangosoft.dtodo.repository.IInventarioSucursalRepository;
import xyz.pangosoft.dtodo.repository.IProformaRepository;
import xyz.pangosoft.dtodo.service.IDashboardService;
import xyz.pangosoft.dtodo.service.IUsuarioService;
import xyz.pangosoft.dtodo.util.Utils;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardServiceImpl implements IDashboardService {
    private final IFacturaRepository facturas;
    private final IProformaRepository proformas;
    private final IInventarioSucursalRepository inventarios;
    private final IUsuarioService usuarios;

    @Override
    public DashboardPersonalDto personal(int anio, int mes) {
        exigirRol("ROLE_ADMIN", "ROLE_COBRADOR", "ROLE_VENDEDOR");
        Integer idUsuario = usuarioAutenticado();
        IndicadoresServiceImpl.validar(anio, mes);
        LocalDate inicio = LocalDate.of(anio, mes, 1);
        Date desde = fecha(inicio);
        Date hasta = fecha(inicio.plusMonths(1));
        DashboardPersonalDto dto = new DashboardPersonalDto();
        dto.setAnio(anio);
        dto.setMes(mes);
        if (tieneRol("ROLE_ADMIN") || tieneRol("ROLE_COBRADOR")) {
            Resumen ventas = resumen(facturas.actividadDashboard(idUsuario, desde, hasta));
            facturas.findAllListadoDto(desde, hasta, idUsuario,
                    PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "fecha", "idFactura")))
                    .forEach(f -> ventas.getRecientes().add(documento(f.getIdFactura(),
                            (f.getSerie() == null ? "" : f.getSerie() + "-") + f.getNoFactura(),
                            f.getFecha(), f.getCliente(), f.getEstado(), f.getTotal())));
            dto.setVentas(ventas);
        }
        Resumen cotizaciones = resumen(proformas.actividadDashboard(idUsuario, desde, hasta));
        proformas.findAllListadoDto(desde, hasta, idUsuario,
                PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "fechaEmision", "idProforma")))
                .forEach(p -> cotizaciones.getRecientes().add(documento(p.getIdProforma(), p.getNoProforma(),
                        p.getFechaEmision(), p.getCliente(), p.getEstado(), p.getTotal())));
        dto.setProformas(cotizaciones);
        return dto;
    }

    @Override
    public DashboardInventarioDto inventario() {
        exigirRol("ROLE_ADMIN", "ROLE_INVENTARIO");
        Usuario usuario = usuarios.findById(usuarioAutenticado());
        if (usuario == null || usuario.getSucursal() == null || usuario.getSucursal().getIdSucursal() == null) {
            throw new AccessDeniedException("No se pudo identificar la sucursal de la sesión.");
        }
        DashboardInventarioDto dto = inventarios.resumenDashboard(usuario.getSucursal().getIdSucursal());
        DashboardInventarioDto resultado = new DashboardInventarioDto(dto.getProductos(),
                dto.getSinExistencia() == null ? 0L : dto.getSinExistencia(),
                dto.getBajoMinimo() == null ? 0L : dto.getBajoMinimo());
        resultado.setMenorExistencia(inventarios.findListado(usuario.getSucursal().getIdSucursal(), "",
                PageRequest.of(0, 5, Sort.by("stock", "idInventarioSucursal"))).getContent());
        return resultado;
    }

    private static Integer usuarioAutenticado() {
        Integer id = Utils.idUsuarioAutenticado();
        if (id == null) {
            throw new AccessDeniedException("No se pudo identificar al usuario de la sesión.");
        }
        return id;
    }

    private static boolean tieneRol(String rol) {
        return Utils.tieneRol(SecurityContextHolder.getContext().getAuthentication(), rol);
    }

    private static void exigirRol(String... roles) {
        for (String rol : roles) {
            if (tieneRol(rol)) {
                return;
            }
        }
        throw new AccessDeniedException("No tiene acceso a este resumen.");
    }

    private static Date fecha(LocalDate fecha) {
        return Date.from(fecha.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    private static Resumen resumen(List<ActividadDashboardDto> actividad) {
        Resumen dto = new Resumen();
        dto.setActividad(actividad);
        for (ActividadDashboardDto dia : actividad) {
            dto.setCantidad(dto.getCantidad() + dia.getCantidad());
            dto.setTotal(dto.getTotal().add(dia.getTotal()));
        }
        return dto;
    }

    private static Documento documento(Long id, String numero, Date fecha, String cliente, String estado,
            java.math.BigDecimal total) {
        Documento dto = new Documento();
        dto.setId(id);
        dto.setNumero(numero);
        dto.setFecha(fecha);
        dto.setCliente(cliente);
        dto.setEstado(estado);
        dto.setTotal(total);
        return dto;
    }
}
