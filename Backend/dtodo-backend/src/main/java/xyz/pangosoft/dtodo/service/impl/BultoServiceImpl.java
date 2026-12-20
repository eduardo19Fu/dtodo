package xyz.pangosoft.dtodo.service.impl;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JREmptyDataSource;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import xyz.pangosoft.dtodo.dto.BultoDto;
import xyz.pangosoft.dtodo.dto.ClienteEmpacadoDto;
import xyz.pangosoft.dtodo.error.exceptions.NotFoundException;
import xyz.pangosoft.dtodo.error.exceptions.ReglaNegocioException;
import xyz.pangosoft.dtodo.error.exceptions.ReportGenerationException;
import xyz.pangosoft.dtodo.model.Bulto;
import xyz.pangosoft.dtodo.model.BultoDetalle;
import xyz.pangosoft.dtodo.model.Cliente;
import xyz.pangosoft.dtodo.model.Proforma;
import xyz.pangosoft.dtodo.model.Usuario;
import xyz.pangosoft.dtodo.repository.IBultoRepository;
import xyz.pangosoft.dtodo.repository.IProformaRepository;
import xyz.pangosoft.dtodo.service.IAmbitoVendedorService;
import xyz.pangosoft.dtodo.service.IBultoService;
import xyz.pangosoft.dtodo.service.IUsuarioService;

@Service
@RequiredArgsConstructor
@Slf4j
public class BultoServiceImpl implements IBultoService {

    static final String PLANTILLA = "/reports/etiqueta_bulto.jrxml";
    private static final DateTimeFormatter FECHA_VISIBLE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final IBultoRepository bultoRepository;
    private final IProformaRepository proformaRepository;
    private final IAmbitoVendedorService ambito;
    private final IUsuarioService usuarioService;

    @Transactional(readOnly = true)
    @Override
    public List<ClienteEmpacadoDto> clientes() {
        return bultoRepository.clientesConEmpacados().stream()
                .map(fila -> new ClienteEmpacadoDto((Integer) fila[0], (String) fila[1], ((Number) fila[2]).longValue()))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    @Override
    public List<BultoDto> delCliente(Integer idCliente) {
        return bultoRepository.delClienteEmpacado(idCliente).stream().map(this::aDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    @Override
    public List<BultoDto> delPedido(Long idProforma) {
        return bultoRepository.delPedido(idProforma).stream().map(this::aDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    @Override
    public byte[] etiqueta(Long idBulto) {
        Bulto bulto = cargar(idBulto);
        if (!Bulto.CERRADO.equals(bulto.getEstado())) {
            throw new ReglaNegocioException("El bulto todavía está abierto: ciérralo para imprimir su etiqueta.");
        }
        Set<String> pedidos = new TreeSet<>();
        for (BultoDetalle detalle : bulto.getDetalles()) {
            proformaRepository.findById(detalle.getEmpaqueDetalle().getEmpaque().getIdProforma())
                    .ifPresent(pedido -> pedidos.add(pedido.getNoProforma()));
        }
        Cliente cliente = bulto.getCliente();
        Map<String, Object> parametros = new HashMap<>();
        parametros.put("CLIENTE", cliente.getNombreNegocio() != null && !cliente.getNombreNegocio().trim().isEmpty()
                ? cliente.getNombreNegocio() : cliente.getNombre());
        parametros.put("RUTA", cliente.getRuta() == null ? null : cliente.getRuta().getNombre());
        parametros.put("PEDIDOS", String.join(", ", pedidos));
        parametros.put("NUMERO", bulto.getNumero());
        parametros.put("TOTAL", total(bulto));
        parametros.put("FECHA", FECHA_VISIBLE.format(bulto.getFechaCreacion()));
        parametros.put("SUCURSAL", bulto.getSucursal() == null ? null : bulto.getSucursal().getNombre());
        try (InputStream plantilla = getClass().getResourceAsStream(PLANTILLA)) {
            if (plantilla == null) {
                throw new ReportGenerationException("No se encontró la plantilla de la etiqueta " + PLANTILLA + ".", null);
            }
            JasperReport reporte = JasperCompileManager.compileReport(plantilla);
            JasperPrint impresion = JasperFillManager.fillReport(reporte, parametros, new JREmptyDataSource(1));
            return JasperExportManager.exportReportToPdf(impresion);
        } catch (JRException | IOException excepcion) {
            log.error("No fue posible generar la etiqueta del bulto {}", idBulto, excepcion);
            throw new ReportGenerationException("No fue posible generar la etiqueta del bulto.", excepcion);
        }
    }

    // ------------------------------------------------------------------------------------------ apoyo

    private Bulto cargar(Long idBulto) {
        return bultoRepository.findById(idBulto).orElseThrow(() -> new NotFoundException("El bulto solicitado no existe."));
    }

    /** El N de «n de N»: las cajas estimadas del pedido; en un bulto de la pantalla anterior, los bultos del día del cliente. */
    private int total(Bulto bulto) {
        if (bulto.getEmpaque() != null && bulto.getEmpaque().getCajasEstimadas() != null) {
            return bulto.getEmpaque().getCajasEstimadas();
        }
        LocalDate dia = bulto.getFechaCreacion().toLocalDate();
        return (int) bultoRepository.countByCliente_IdClienteAndFechaCreacionGreaterThanEqualAndFechaCreacionLessThan(
                bulto.getCliente().getIdCliente(), dia.atStartOfDay(), dia.plusDays(1).atStartOfDay());
    }

    private BultoDto aDto(Bulto bulto) {
        BultoDto dto = new BultoDto();
        dto.setIdBulto(bulto.getIdBulto());
        dto.setIdCliente(bulto.getCliente() == null ? null : bulto.getCliente().getIdCliente());
        dto.setCliente(bulto.getCliente() == null ? null : bulto.getCliente().getNombre());
        dto.setNumero(bulto.getNumero());
        dto.setTotal(total(bulto));
        dto.setEstado(bulto.getEstado());
        dto.setEtiquetaDesactualizada(bulto.getEmpaque() != null && Bulto.CERRADO.equals(bulto.getEstado())
                && bulto.getTotalEtiqueta() != null && !bulto.getTotalEtiqueta().equals(bulto.getEmpaque().getCajasEstimadas()));
        dto.setUsuario(nombre(bulto.getUsuario()));
        dto.setFechaCreacion(bulto.getFechaCreacion());
        Map<Long, String> numeros = new HashMap<>();
        for (BultoDetalle detalle : bulto.getDetalles()) {
            Long idProforma = detalle.getEmpaqueDetalle().getEmpaque().getIdProforma();
            String noProforma = numeros.computeIfAbsent(idProforma,
                    id -> proformaRepository.findById(id).map(Proforma::getNoProforma).orElse(""));
            BultoDto.Linea linea = new BultoDto.Linea();
            linea.setIdEmpaqueDetalle(detalle.getEmpaqueDetalle().getIdEmpaqueDetalle());
            linea.setIdProforma(idProforma);
            linea.setNoProforma(noProforma);
            linea.setCodigo(detalle.getEmpaqueDetalle().getProducto().getCodProducto());
            linea.setProducto(detalle.getEmpaqueDetalle().getProducto().getNombre());
            linea.setCantidad(detalle.getCantidad());
            dto.getLineas().add(linea);
        }
        return dto;
    }

    private Usuario usuarioSesion() {
        Integer idUsuario = ambito.idUsuarioActual();
        if (idUsuario == null) {
            throw new ReglaNegocioException("No se pudo identificar al usuario de la sesión.");
        }
        return usuarioService.findById(idUsuario);
    }

    private static String nombre(Usuario usuario) {
        if (usuario == null) {
            return null;
        }
        return ((usuario.getPrimerNombre() == null ? "" : usuario.getPrimerNombre()) + " "
                + (usuario.getApellido() == null ? "" : usuario.getApellido())).trim();
    }
}
