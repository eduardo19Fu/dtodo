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
import xyz.pangosoft.dtodo.dto.CrearBultoDto;
import xyz.pangosoft.dtodo.dto.PendienteBultoDto;
import xyz.pangosoft.dtodo.error.exceptions.NotFoundException;
import xyz.pangosoft.dtodo.error.exceptions.ReglaNegocioException;
import xyz.pangosoft.dtodo.error.exceptions.ReportGenerationException;
import xyz.pangosoft.dtodo.model.Bulto;
import xyz.pangosoft.dtodo.model.BultoDetalle;
import xyz.pangosoft.dtodo.model.Cliente;
import xyz.pangosoft.dtodo.model.EmpaqueDetalle;
import xyz.pangosoft.dtodo.model.Proforma;
import xyz.pangosoft.dtodo.model.Sucursal;
import xyz.pangosoft.dtodo.model.Usuario;
import xyz.pangosoft.dtodo.model.enums.EstadoPedidoEnum;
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
    public PendienteBultoDto delCliente(Integer idCliente) {
        PendienteBultoDto dto = new PendienteBultoDto();
        dto.setIdCliente(idCliente);
        for (Object[] fila : bultoRepository.lineasEmpacadas(idCliente)) {
            EmpaqueDetalle detalle = (EmpaqueDetalle) fila[0];
            int enBultos = ((Number) fila[4]).intValue();
            PendienteBultoDto.Linea linea = new PendienteBultoDto.Linea();
            linea.setIdEmpaqueDetalle(detalle.getIdEmpaqueDetalle());
            linea.setIdProforma((Long) fila[2]);
            linea.setNoProforma((String) fila[3]);
            linea.setCodigo(detalle.getProducto().getCodProducto());
            linea.setProducto(detalle.getProducto().getNombre());
            linea.setEmpacada(detalle.getCantidadEmpacada());
            linea.setEnBultos(enBultos);
            linea.setPendiente(detalle.getCantidadEmpacada() - enBultos);
            dto.getLineas().add(linea);
        }
        LocalDate hoy = LocalDate.now();
        List<Bulto> delDia = bultoRepository.findByCliente_IdClienteAndFechaCreacionGreaterThanEqualAndFechaCreacionLessThanOrderByNumero(
                idCliente, hoy.atStartOfDay(), hoy.plusDays(1).atStartOfDay());
        dto.setBultos(delDia.stream().map(bulto -> aDto(bulto, delDia.size())).collect(Collectors.toList()));
        if (!delDia.isEmpty()) {
            dto.setCliente(delDia.get(0).getCliente().getNombre());
        } else {
            bultoRepository.clientesConEmpacados().stream().filter(fila -> idCliente.equals(fila[0])).findFirst()
                    .ifPresent(fila -> dto.setCliente((String) fila[1]));
        }
        return dto;
    }

    @Transactional
    @Override
    public BultoDto crear(Integer idCliente, CrearBultoDto solicitud) {
        if (solicitud == null || solicitud.getLineas() == null || solicitud.getLineas().isEmpty()) {
            throw new ReglaNegocioException("Indique lo que lleva el bulto.");
        }
        Map<Long, Object[]> disponibles = new LinkedHashMap<>();
        for (Object[] fila : bultoRepository.lineasEmpacadas(idCliente)) {
            disponibles.put(((EmpaqueDetalle) fila[0]).getIdEmpaqueDetalle(), fila);
        }
        Map<Long, Integer> pedidas = new LinkedHashMap<>();
        for (CrearBultoDto.Linea linea : solicitud.getLineas()) {
            if (linea == null || linea.getIdEmpaqueDetalle() == null || !disponibles.containsKey(linea.getIdEmpaqueDetalle())) {
                throw new ReglaNegocioException("Una de las líneas no es del cliente o ya no está empacada.");
            }
            if (linea.getCantidad() == null || linea.getCantidad() <= 0) {
                throw new ReglaNegocioException("La cantidad de cada línea del bulto debe ser mayor que cero.");
            }
            pedidas.merge(linea.getIdEmpaqueDetalle(), linea.getCantidad(), Integer::sum);
        }
        Bulto bulto = Bulto.builder().usuario(usuarioSesion()).fechaCreacion(LocalDateTime.now()).build();
        for (Map.Entry<Long, Integer> pedida : pedidas.entrySet()) {
            Object[] fila = disponibles.get(pedida.getKey());
            EmpaqueDetalle detalle = (EmpaqueDetalle) fila[0];
            int pendiente = detalle.getCantidadEmpacada() - ((Number) fila[4]).intValue();
            if (pedida.getValue() > pendiente) {
                throw new ReglaNegocioException("De " + detalle.getProducto().getNombre() + " solo quedan " + pendiente
                        + " por poner en bultos y se intentó poner " + pedida.getValue() + ".");
            }
            bulto.getDetalles().add(BultoDetalle.builder().bulto(bulto).empaqueDetalle(detalle).cantidad(pedida.getValue()).build());
            if (bulto.getSucursal() == null) {
                bulto.setSucursal(detalle.getEmpaque().getSucursal());
            }
        }
        Cliente cliente = proformaRepository.findById(((Number) disponibles.get(pedidas.keySet().iterator().next())[2]).longValue())
                .map(Proforma::getCliente).orElseThrow(() -> new NotFoundException("El cliente del pedido no existe."));
        bulto.setCliente(cliente);
        LocalDate hoy = LocalDate.now();
        long previos = bultoRepository.countByCliente_IdClienteAndFechaCreacionGreaterThanEqualAndFechaCreacionLessThan(idCliente,
                hoy.atStartOfDay(), hoy.plusDays(1).atStartOfDay());
        bulto.setNumero((int) previos + 1);
        Bulto guardado = bultoRepository.save(bulto);
        return aDto(guardado, (int) previos + 1);
    }

    @Transactional
    @Override
    public void eliminar(Long idBulto) {
        Bulto bulto = cargar(idBulto);
        for (BultoDetalle detalle : bulto.getDetalles()) {
            Long idProforma = detalle.getEmpaqueDetalle().getEmpaque().getIdProforma();
            Proforma pedido = proformaRepository.findById(idProforma).orElse(null);
            if (pedido != null && pedido.getEstadoPedido() != EstadoPedidoEnum.EMPACADA) {
                throw new ReglaNegocioException("El pedido " + pedido.getNoProforma() + " ya salió a ruta; el bulto no se puede deshacer.");
            }
        }
        bultoRepository.delete(bulto);
    }

    @Transactional(readOnly = true)
    @Override
    public List<BultoDto> delPedido(Long idProforma) {
        return bultoRepository.delPedido(idProforma).stream().map(bulto -> aDto(bulto, totalDelDia(bulto))).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    @Override
    public byte[] etiqueta(Long idBulto) {
        Bulto bulto = cargar(idBulto);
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
        parametros.put("TOTAL", totalDelDia(bulto));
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

    private int totalDelDia(Bulto bulto) {
        LocalDate dia = bulto.getFechaCreacion().toLocalDate();
        return (int) bultoRepository.countByCliente_IdClienteAndFechaCreacionGreaterThanEqualAndFechaCreacionLessThan(
                bulto.getCliente().getIdCliente(), dia.atStartOfDay(), dia.plusDays(1).atStartOfDay());
    }

    private BultoDto aDto(Bulto bulto, int totalDelDia) {
        BultoDto dto = new BultoDto();
        dto.setIdBulto(bulto.getIdBulto());
        dto.setIdCliente(bulto.getCliente() == null ? null : bulto.getCliente().getIdCliente());
        dto.setCliente(bulto.getCliente() == null ? null : bulto.getCliente().getNombre());
        dto.setNumero(bulto.getNumero());
        dto.setTotalDelDia(totalDelDia);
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
