package xyz.pangosoft.dtodo.service.impl;

import xyz.pangosoft.dtodo.dto.ProformaFechaDto;
import xyz.pangosoft.dtodo.dto.ProformaDto;
import xyz.pangosoft.dtodo.dto.DetalleDocumentoDto;
import xyz.pangosoft.dtodo.dto.DocumentoOrigenNotaDto;
import xyz.pangosoft.dtodo.dto.DocumentoRecienteNotaDto;
import xyz.pangosoft.dtodo.dto.UsuarioDto;
import xyz.pangosoft.dtodo.error.exceptions.DataAccessException;
import xyz.pangosoft.dtodo.error.exceptions.BadRequestException;
import xyz.pangosoft.dtodo.error.exceptions.NoContentException;
import xyz.pangosoft.dtodo.error.exceptions.NotFoundException;
import xyz.pangosoft.dtodo.error.exceptions.ReportGenerationException;
import xyz.pangosoft.dtodo.model.Estado;
import xyz.pangosoft.dtodo.model.DetalleProforma;
import xyz.pangosoft.dtodo.model.Proforma;
import xyz.pangosoft.dtodo.model.enums.EstadoPedidoEnum;
import xyz.pangosoft.dtodo.model.enums.TipoProformaEnum;
import xyz.pangosoft.dtodo.repository.IProformaRepository;
import xyz.pangosoft.dtodo.service.IEstadoService;
import xyz.pangosoft.dtodo.service.IProformaService;
import xyz.pangosoft.dtodo.service.IUsuarioService;
import xyz.pangosoft.dtodo.util.Utils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.JRParameter;
import net.sf.jasperreports.engine.export.ooxml.JRXlsxExporter;
import net.sf.jasperreports.export.SimpleExporterInput;
import net.sf.jasperreports.export.SimpleOutputStreamExporterOutput;
import net.sf.jasperreports.export.SimpleXlsxReportConfiguration;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;

import java.io.FileNotFoundException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import java.math.BigDecimal;
import java.time.LocalDate;

import java.sql.Connection;
import java.sql.SQLException;

import java.text.ParseException;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProformaServiceImpl implements IProformaService {

    /** Rango que abarca todo el historial de proformas al buscar sin fechas. */
    static final String INICIO_HISTORIAL = "2000-01-01";
    static final String FIN_HISTORIAL = "2100-12-31";

    private final IProformaRepository proformaRepository;
    /** Días de vigencia de una proforma mayorista, contados desde su emisión. */
    static final int VIGENCIA_DIAS_MAYORISTA = 15;
    static final String COPIA_CLIENTE = "CLIENTE";
    static final String COPIA_TIENDA = "TIENDA";

    private final IEstadoService estadoService;
    private final IUsuarioService usuarioService;
    private final DataSource dataSource;

    @Transactional(readOnly = true)
    @Override
    public List<Proforma> findAll() {
        String __method = new Object() {}.getClass().getEnclosingClass().getSimpleName() + "::" + new Object() {}.getClass().getEnclosingMethod().getName();
        log.debug("Enter {}", __method);

        try {
            List<Proforma> proformas = new ArrayList<>();
            proformas = proformaRepository.findAll(Sort.by(Direction.DESC, "fechaEmision"));

            if(!proformas.isEmpty()) {
                log.info("Devolviendo listado de proformas");
                return proformas;
            } else {
                log.warn("No existen proformas disponibles");
                throw new NoContentException("No existen proformas disponibles");
            }
        } catch (DataAccessException e) {
            log.error("Ha ocurrido un error a nivel de base de datos: {}", e);
            throw new DataAccessException("Ha ocurrido un error a nivel de base de datos => ", e);
        } catch (Exception e) {
            log.error("Ha ocurrido un error inesperado: {}", e);
            throw new RuntimeException("Ha ocurrido un error inesperado: ", e);
        } finally {
            log.debug("{} Exit", __method);
        }
    }

    @Transactional(readOnly = true)
    @Override
    public Page<Proforma> findAll(Pageable pageable) {
        String __method = new Object() {}.getClass().getEnclosingClass().getSimpleName() + "::" + new Object() {}.getClass().getEnclosingMethod().getName();
        log.debug("Enter {}", __method);

        try {
            Page<Proforma> proformasPaginadas = proformaRepository.findAll(pageable);

            if(!proformasPaginadas.isEmpty()) {
                log.info("Devolviendo listado de proformas por página: {}", pageable.getPageNumber());
                return proformasPaginadas;
            } else {
                log.info("No existen proformas disponibles");
                throw new NoContentException("No existen proformas disponibles para la página: " + pageable.getPageNumber());
            }
        } catch (DataAccessException e) {
            log.error("Ha ocurrido un error a nivel de base de datos: {}", e);
            throw new DataAccessException("Ha ocurrido un error a nivel de base de datos => ", e);
        } catch (Exception e) {
            log.error("Ha ocurrido un error inesperado: {}", e);
            throw new RuntimeException("Ha ocurrido un error inesperado: ", e);
        } finally {
            log.debug("{} Exit", __method);
        }
    }

    @Transactional(readOnly = true)
    @Override
    public Page<ProformaDto> findAllListadoDto(String fechaIni, String fechaFin, Integer idUsuario, Pageable pageable) {
        Date[] rango = parseDateRange(fechaIni, fechaFin);
        try {
            return proformaRepository.findAllListadoDto(rango[0], rango[1], idUsuario, pageable);
        } catch (org.springframework.dao.DataAccessException e) {
            log.error("Error al consultar el listado paginado de proformas: {}", e.getMessage());
            throw new DataAccessException("Ha ocurrido un error al consultar las proformas", e);
        }
    }

    @Transactional(readOnly = true)
    @Override
    public Page<ProformaDto> searchListadoDto(String fechaIni, String fechaFin, String filtro, Integer idUsuario, Pageable pageable) {
        Date[] rango = parseDateRange(fechaIni, fechaFin);
        String filtroAdaptado = filtro == null ? "" : filtro.trim().replaceAll("\\s+", " ");
        try {
            return proformaRepository.searchListadoDto(rango[0], rango[1], idUsuario, filtroAdaptado, pageable);
        } catch (org.springframework.dao.DataAccessException e) {
            log.error("Error al filtrar el listado de proformas: {}", e.getMessage());
            throw new DataAccessException("Ha ocurrido un error al filtrar las proformas", e);
        }
    }

    @Transactional(readOnly = true)
    @Override
    public Page<ProformaDto> findUltimasListadoDto(String filtro, Integer idUsuario, Pageable pageable) {
        String filtroNormalizado = filtro == null ? "" : filtro.trim().toLowerCase();
        if (!filtroNormalizado.isEmpty()) {
            // Al buscar por cliente, NIT, vendedor, usuario o número se consulta TODO el historial: filtrar solo entre las últimas 500
            // dejaba sin resultados a los clientes cuyas proformas ya no estaban entre ellas.
            return searchListadoDto(INICIO_HISTORIAL, FIN_HISTORIAL, filtro, idUsuario, pageable);
        }
        try {
            List<ProformaDto> proformas = proformaRepository.findUltimasListadoDto(idUsuario, PageRequest.of(0, 500));
            ordenarProformas(proformas, pageable.getSort());
            int inicio = Math.min((int) pageable.getOffset(), proformas.size());
            int fin = Math.min(inicio + pageable.getPageSize(), proformas.size());
            return new PageImpl<>(proformas.subList(inicio, fin), pageable, proformas.size());
        } catch (org.springframework.dao.DataAccessException e) {
            log.error("Error al consultar las últimas 500 proformas: {}", e.getMessage());
            throw new DataAccessException("Ha ocurrido un error al consultar las últimas proformas", e);
        }
    }

    @Transactional(readOnly = true)
    @Override
    public Long totalProformas(Integer idUsuario) {
        try {
            return proformaRepository.countByUsuario(idUsuario);
        } catch (org.springframework.dao.DataAccessException e) {
            log.error("Error al contar las proformas: {}", e.getMessage());
            throw new DataAccessException("Ha ocurrido un error al contar las proformas", e);
        }
    }

    private boolean coincideFiltro(ProformaDto proforma, String filtro) {
        return contiene(proforma.getCliente(), filtro)
                || contiene(proforma.getNitCliente(), filtro)
                || contiene(proforma.getVendedor(), filtro)
                || contiene(proforma.getUsuario(), filtro)
                || contiene(proforma.getNoProforma(), filtro);
    }

    private boolean contiene(Object valor, String filtro) {
        return valor != null && valor.toString().toLowerCase().contains(filtro);
    }

    private void ordenarProformas(List<ProformaDto> proformas, Sort sort) {
        Comparator<ProformaDto> comparador = null;
        for (Sort.Order order : sort) {
            Comparator<ProformaDto> comparadorCampo = (primera, segunda) -> compararValores(
                    obtenerValorOrden(primera, order.getProperty()),
                    obtenerValorOrden(segunda, order.getProperty()));
            if (order.isDescending()) {
                comparadorCampo = comparadorCampo.reversed();
            }
            comparador = comparador == null ? comparadorCampo : comparador.thenComparing(comparadorCampo);
        }
        if (comparador != null) {
            proformas.sort(comparador);
        }
    }

    private Comparable<?> obtenerValorOrden(ProformaDto proforma, String propiedad) {
        switch (propiedad) {
            case "noProforma": return normalizar(proforma.getNoProforma());
            case "cliente.nombre": return normalizar(proforma.getCliente());
            case "usuario.primerNombre":
            case "usuario.apellido": return normalizar(proforma.getVendedor());
            case "usuario.usuario": return normalizar(proforma.getUsuario());
            case "total": return proforma.getTotal();
            case "estado.estado": return normalizar(proforma.getEstado());
            default: return proforma.getFechaEmision();
        }
    }

    private String normalizar(String valor) {
        return valor == null ? null : valor.toLowerCase();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private int compararValores(Comparable primero, Comparable segundo) {
        if (primero == null && segundo == null) {
            return 0;
        }
        if (primero == null) {
            return 1;
        }
        if (segundo == null) {
            return -1;
        }
        return primero.compareTo(segundo);
    }

    @Transactional(readOnly = true)
    @Override
    public Page<DetalleDocumentoDto> findDetalleDto(Long idProforma, Pageable pageable) {
        if (!proformaRepository.existsById(idProforma)) {
            throw new NotFoundException("La proforma con ID " + idProforma + " no existe");
        }
        try {
            return proformaRepository.findDetalleDto(idProforma, pageable).map(this::mapDetalleDocumentoDto);
        } catch (org.springframework.dao.DataAccessException e) {
            log.error("Error al consultar el detalle de la proforma {}: {}", idProforma, e.getMessage());
            throw new DataAccessException("Ha ocurrido un error al consultar el detalle de la proforma", e);
        }
    }

    private DetalleDocumentoDto mapDetalleDocumentoDto(Object[] fila) {
        return new DetalleDocumentoDto(
                ((Number) fila[0]).longValue(),
                ((Number) fila[1]).intValue(),
                (String) fila[2],
                (String) fila[3],
                ((Number) fila[4]).intValue(),
                toBigDecimal(fila[5]),
                (Number) fila[6],
                toBigDecimal(fila[7]),
                fila.length > 8 ? (String) fila[8] : null);
    }

    private BigDecimal toBigDecimal(Object valor) {
        return valor instanceof BigDecimal ? (BigDecimal) valor : new BigDecimal(valor.toString());
    }

    @Transactional(readOnly = true)
    @Override
    public DocumentoOrigenNotaDto findOrigenNotaDto(String noProforma) {
        return proformaRepository.findOrigenNotaDto(noProforma)
                .orElseThrow(() -> new NotFoundException("No existe proforma con el número: " + noProforma));
    }

    @Transactional(readOnly = true)
    @Override
    public List<DocumentoRecienteNotaDto> findRecientesParaNota(Integer idCliente, int limite) {
        return proformaRepository.findRecientesParaNota(idCliente, PageRequest.of(0, Math.max(1, Math.min(limite, 50))));
    }

    private Date[] parseDateRange(String fechaIni, String fechaFin) {
        if (fechaIni == null || fechaIni.trim().isEmpty() || fechaFin == null || fechaFin.trim().isEmpty()) {
            throw new BadRequestException("Debe ingresar un rango de fechas válido", null);
        }
        try {
            Date inicio = Utils.stringToDate(fechaIni);
            Date fin = Utils.stringToDate(fechaFin);
            if (fin.before(inicio)) {
                throw new BadRequestException("La fecha final no puede ser anterior a la fecha inicial", null);
            }
            Calendar calendario = Calendar.getInstance();
            calendario.setTime(fin);
            calendario.add(Calendar.DAY_OF_MONTH, 1);
            return new Date[] { inicio, calendario.getTime() };
        } catch (ParseException e) {
            throw new BadRequestException("El formato del rango de fechas no es válido", e);
        }
    }

    @Transactional(readOnly = true)
    @Override
    public Proforma findProforma(Long idproforma) {
        String __method = new Object() {}.getClass().getEnclosingClass().getSimpleName() + "::" + new Object() {}.getClass().getEnclosingMethod().getName();
        log.debug("Enter {}", __method);

        try {
            Proforma proforma = proformaRepository.findById(idproforma).orElse(null);

            if(proforma != null) {
                log.info("Devolviendo proforma: {}", proforma);
                return proforma;
            } else {
                log.warn("No existe proforma disponible con el ID: {}", idproforma);
                throw new NotFoundException("No existe proforma con el ID: " + idproforma);
            }
        } catch (DataAccessException e) {
            log.error("Ha ocurrido un error a nivel de base de datos: {}", e);
            throw new DataAccessException("Ha ocurrido un error a nivel de base de datos => ", e);
        } finally {
            log.debug("{} Exit", __method);
        }
    }

    @Transactional(readOnly = true)
    @Override
    public Proforma findByNoProforma(String noProforma) {
        log.debug("Buscando proforma por noProforma: {}", noProforma);
        return proformaRepository.findProformaByNoProforma(noProforma)
                .orElseThrow(() -> new NotFoundException("No existe proforma con el número: " + noProforma));
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public Proforma save(Proforma proforma, Long idproforma) {
        String __method = new Object() {}.getClass().getEnclosingClass().getSimpleName() + "::" + new Object() {}.getClass().getEnclosingMethod().getName();
        log.debug("Enter {}", __method);

        Proforma newProforma = null;
        Proforma proformaExist = null;
        String noProforma = "";

        validarCantidades(proforma);

        try {
            if (idproforma != null) {
                proformaExist = findProforma(idproforma);
            }

            if (proformaExist != null) {
                TipoProformaEnum tipoProforma = proforma.getTipoProforma() == null
                        ? proformaExist.getTipoProforma() : proforma.getTipoProforma();
                // La vigencia corre desde la emisión: editar la proforma no la extiende.
                LocalDate vencimiento = proformaExist.getFechaVencimiento() != null ? proformaExist.getFechaVencimiento()
                        : (tipoProforma == TipoProformaEnum.MAYORISTA ? LocalDate.now().plusDays(VIGENCIA_DIAS_MAYORISTA) : null);
                Proforma proformaUpdated = proformaExist.toBuilder()
                        .idProforma(proforma.getIdProforma())
                        .noProforma(proforma.getNoProforma())
                        .cliente(proforma.getCliente())
                        .total(proforma.getTotal())
                        .usuario(proforma.getUsuario())
                        .itemsProforma(proforma.getItemsProforma())
                        .estado(proforma.getEstado())
                        .fechaEmision(proforma.getFechaEmision())
                        .tipoProforma(tipoProforma)
                        .ruta(proforma.getRuta())
                        .estadoAutorizacion(proforma.getEstadoAutorizacion())
                        .observaciones(proforma.getObservaciones())
                        .modalidadEntrega(proforma.getModalidadEntrega())
                        .transporte(proforma.getTransporte())
                        .fechaEntregaEstimada(proforma.getFechaEntregaEstimada())
                        .fechaVencimiento(vencimiento)
                        .build();
                return proformaRepository.save(proformaUpdated);
            }

            do {
                noProforma = Utils.generarNoProforma();
            } while (proformaExists(noProforma));

            Estado estado = estadoService.findById(1);
            proforma.setEstado(estado);
            proforma.setNoProforma(noProforma);
            if (proforma.getTipoProforma() == null) {
                proforma.setTipoProforma(TipoProformaEnum.MINORISTA);
            }
            if (proforma.getTipoProforma() == TipoProformaEnum.MAYORISTA) {
                proforma.setFechaVencimiento(LocalDate.now().plusDays(VIGENCIA_DIAS_MAYORISTA));
                // Una proforma mayorista es un pedido desde que se crea, salvo que sea solo una cotización.
                proforma.setEstadoPedido(proforma.isEsCotizacion() ? null : EstadoPedidoEnum.CONFIRMADA);
            } else {
                proforma.setEstadoPedido(null);
            }
            if (proforma.getUsuario() != null) {
                proforma.setSucursal(usuarioService.findById(proforma.getUsuario().getIdUsuario()).getSucursal());
            }

            log.info("Registrando proforma: {}", proforma);
            newProforma = proformaRepository.save(proforma);

            return newProforma;
        } catch (DataAccessException e) {
            log.error("Ha ocurrido un error a nivel de base de datos: {}", e.getMessage());
            throw new DataAccessException("Ha ocurrido un error a nivel de base de datos => " + e.getMessage(), e.getCause());
        } finally {
            log.debug("{} Exit", __method);
        }
    }

    private void validarCantidades(Proforma proforma) {
        if (proforma == null || proforma.getItemsProforma() == null) {
            throw new BadRequestException("La proforma debe incluir el detalle de productos.", null);
        }

        for (DetalleProforma item : proforma.getItemsProforma()) {
            if (item == null || item.getCantidad() == null) {
                throw new BadRequestException("La cantidad de todos los productos es obligatoria.", null);
            }
            if (item.getCantidad() <= 0) {
                throw new BadRequestException("La cantidad de todos los productos debe ser mayor a 0.", null);
            }
        }
    }

    @Transactional(rollbackFor = {Exception.class, DataAccessException.class})
    @Override
    public void delete(Proforma proforma) {
        String __method = new Object() {}.getClass().getEnclosingClass().getSimpleName() + "::" + new Object() {}.getClass().getEnclosingMethod().getName();
        log.debug("Enter {}", __method);

        try {
            if(proforma != null) {
                log.info("Eliminando proforma con ID: {}", proforma.getIdProforma());
                proformaRepository.deleteById(proforma.getIdProforma());
            } else {
                log.warn("Proforma a eliminar no se encuentra registrado");
            }
        } catch (DataAccessException e) {
            log.error("Ha ocurrido un error a nivel de base de datos: {}", e);
            throw new DataAccessException("Ha ocurrido un error a nivel de base de datos => " + e.getMessage(), e.getCause());
        } catch (Exception e) {
            log.error("Ha ocurrido un error inesperado: {}", e);
            throw new RuntimeException("Ha ocurrido un error inesperado: " + e.getMessage());
        }
    }

    @Override
    public List<Proforma> proformasPorFecha(String iniDate, String endDate) {
        String __method = new Object() {}.getClass().getEnclosingClass().getSimpleName() + "::" + new Object() {}.getClass().getEnclosingMethod().getName();
        log.debug("Enter {}", __method);

        try {
            if((!iniDate.isEmpty() && !endDate.isEmpty()) || (iniDate != null && endDate != null)) {
                Date fechaIni = Utils.stringToDate(iniDate);
                Date fechaFin = Utils.stringToDate(endDate);
                // List<Proforma> proformas = proformaRepository.findAllProformas(fechaIni, fechaFin);
                List<Proforma> proformas = proformaRepository.findAllByFechaEmisionBetween(fechaIni, fechaFin);

                if (!proformas.isEmpty()) {
                    log.info("Obteniendo listado de proformas registradas entre {} y {}", iniDate, endDate);
                    return proformas;
                } else {
                    log.warn("No se encuentra registrado ninguna proforma en el rango de fechas {} y {} indicado", iniDate, endDate);
                    throw new NoContentException("No existe ninguna proforma registrada en el rango de fechas indicado");
                }
            } else {
                log.warn("Parámetros de fecha fueron enviados vacío y no puedes ser convertidos.");
                throw new NoContentException("Parametros de fecha fueron enviados vacios");
            }
        } catch (DataAccessException e) {
            log.error("Ha ocurrido un error a nivel de base de datos: {}", e);
            throw new DataAccessException("Ha ocurrido un error a nivel de base de datos => ", e);
        } catch (ParseException e) {
            log.error("Ha ocurrido un error al tratar de convertir las fechas especificadas");
            throw new xyz.pangosoft.dtodo.error.exceptions.ParseException("Ha ocurrido un error al tratar de convertir las fechas especificadas", e.getCause());
        } catch (Exception e) {
            log.error("Ha ocurrido un error inesperado: {}", e);
            throw new RuntimeException("Ha ocurrido un error inesperado: " + e.getMessage());
        } finally {
            log.debug("{} Exit", __method);
        }
    }

    @Override
    public List<ProformaFechaDto> proformasPorFechaSp(String iniDate, String endDate) {
        String __method = new Object() {}.getClass().getEnclosingClass().getSimpleName() + "::" + new Object() {}.getClass().getEnclosingMethod().getName();
        log.debug("Enter {}", __method);

        try {
            if((!iniDate.isEmpty() && !endDate.isEmpty()) || (iniDate != null && endDate != null)) {
                Date fechaIni = Utils.stringToDate(iniDate);
                Date fechaFin = Utils.stringToDate(endDate);

                List<ProformaFechaDto> proformas = proformaRepository.findAllProformasDto(fechaIni, fechaFin);

                if (!proformas.isEmpty()) {
                    log.info("Obteniendo listado de proformas registradas entre {} y {}", iniDate, endDate);
                    return proformas;
                } else {
                    log.warn("No se encuentra registrado ninguna proforma en el rango de fechas {} y {} indicado", iniDate, endDate);
                    throw new NoContentException("No existe ninguna proforma registrada en el rango de fechas indicado");
                }
            } else {
                log.warn("Parámetros de fecha fueron enviados vacío y no puedes ser convertidos.");
                throw new NoContentException("Parametros de fecha fueron enviados vacios");
            }
        } catch (DataAccessException e) {
            log.error("Ha ocurrido un error a nivel de base de datos: {}", e);
            throw new DataAccessException("Ha ocurrido un error a nivel de base de datos => ", e);
        } catch (ParseException e) {
            log.error("Ha ocurrido un error al tratar de convertir las fechas especificadas");
            throw new xyz.pangosoft.dtodo.error.exceptions.ParseException("Ha ocurrido un error al tratar de convertir las fechas especificadas", e.getCause());
        } finally {
            log.debug("{} Exit", __method);
        }
    }

    @Override
    public byte[] resportDailyProforms(Integer usuario, Date fecha) throws JRException, FileNotFoundException, SQLException {
        return new byte[0];
    }

    @Override
    public byte[] showProforma(Long idproforma) {
        return showProforma(idproforma, COPIA_CLIENTE);
    }

    @Override
    public byte[] showProforma(Long idproforma, String copia) {
        long inicio = System.currentTimeMillis();
        String etapa = "obtener conexión a la base de datos";
        log.info("Iniciando generación del reporte de proforma. idProforma={}", idproforma);

        try (Connection con = dataSource.getConnection()) {
            log.info("Conexión obtenida para reporte de proforma. idProforma={}, motor={} {}",
                    idproforma,
                    con.getMetaData().getDatabaseProductName(),
                    con.getMetaData().getDatabaseProductVersion());

            Map<String, Object> params = new HashMap<>();
            params.put("proformaId", idproforma);
            params.put("COPIA", COPIA_TIENDA.equalsIgnoreCase(copia) ? COPIA_TIENDA : COPIA_CLIENTE);

            boolean mayorista = proformaRepository.findById(idproforma)
                    .map(proforma -> proforma.getTipoProforma() == TipoProformaEnum.MAYORISTA).orElse(false);
            params.put("ES_COTIZACION", proformaRepository.findById(idproforma).map(Proforma::isEsCotizacion).orElse(false));
            String plantilla = mayorista ? "/reports/proforma_mayorista.jrxml" : "/reports/proforma.jrxml";

            etapa = "cargar plantilla " + plantilla;
            try (InputStream file = this.getClass().getResourceAsStream(plantilla)) {
                if (file == null) {
                    throw new ReportGenerationException(
                            "No se encontró la plantilla " + plantilla, null);
                }

                etapa = "compilar plantilla Jasper";
                JasperReport jasperReport = JasperCompileManager.compileReport(file);

                etapa = "ejecutar consulta y llenar reporte Jasper";
                JasperPrint jasperPrint = JasperFillManager.fillReport(jasperReport, params, con);

                etapa = "exportar reporte a PDF";
                byte[] pdf = JasperExportManager.exportReportToPdf(jasperPrint);
                log.info("Reporte de proforma finalizado. idProforma={}, paginas={}, bytes={}, duracionMs={}",
                        idproforma, jasperPrint.getPages().size(), pdf.length,
                        System.currentTimeMillis() - inicio);
                return pdf;
            }
        } catch (ReportGenerationException e) {
            log.error("No fue posible generar la proforma. idProforma={}, etapa={}, duracionMs={}",
                    idproforma, etapa, System.currentTimeMillis() - inicio, e);
            throw e;
        } catch (JRException e) {
            log.error("Error Jasper generando proforma. idProforma={}, etapa={}, causaRaiz={}, duracionMs={}",
                    idproforma, etapa, obtenerMensajeCausaRaiz(e),
                    System.currentTimeMillis() - inicio, e);
            throw new ReportGenerationException(
                    "No se pudo generar la proforma durante la etapa: " + etapa, e);
        } catch (SQLException e) {
            log.error("Error SQL generando proforma. idProforma={}, etapa={}, sqlState={}, errorCode={}, "
                            + "causaRaiz={}, duracionMs={}",
                    idproforma, etapa, e.getSQLState(), e.getErrorCode(), obtenerMensajeCausaRaiz(e),
                    System.currentTimeMillis() - inicio, e);
            throw new xyz.pangosoft.dtodo.error.exceptions.SQLException(
                    "No se pudo generar la proforma durante la etapa: " + etapa, e);
        } catch (Exception e) {
            log.error("Error inesperado generando proforma. idProforma={}, etapa={}, causaRaiz={}, duracionMs={}",
                    idproforma, etapa, obtenerMensajeCausaRaiz(e),
                    System.currentTimeMillis() - inicio, e);
            throw new ReportGenerationException(
                    "No se pudo generar la proforma durante la etapa: " + etapa, e);
        }
    }

    private String obtenerMensajeCausaRaiz(Throwable error) {
        Throwable causa = error;
        while (causa.getCause() != null && causa.getCause() != causa) {
            causa = causa.getCause();
        }
        return causa.getClass().getSimpleName() + ": " + causa.getMessage();
    }

    @Transactional(readOnly = true)
    @Override
    public List<UsuarioDto> findUsuariosExportacion() {
        try {
            return proformaRepository.findUsuariosConProformas();
        } catch (org.springframework.dao.DataAccessException e) {
            log.error("No fue posible consultar los usuarios con proformas: {}", e.getMessage());
            throw new DataAccessException("No fue posible consultar los usuarios con proformas", e);
        }
    }

    @Transactional(readOnly = true)
    @Override
    public byte[] proformasExcel(String fechaIni, String fechaFin, boolean todas, Integer idUsuario) {
        if (idUsuario != null && idUsuario <= 0) {
            throw new BadRequestException("El usuario seleccionado no es válido", null);
        }
        Date[] rango = todas ? null : parseDateRange(fechaIni, fechaFin);
        try (Connection connection = dataSource.getConnection();
             InputStream template = getClass().getResourceAsStream("/reports/proformas_excel.jrxml");
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            if (template == null) {
                throw new ReportGenerationException("No se encontró la plantilla del reporte de proformas", null);
            }

            Map<String, Object> parameters = new HashMap<>();
            parameters.put(JRParameter.IS_IGNORE_PAGINATION, true);
            parameters.put("FECHA_INI", todas ? null : rango[0]);
            parameters.put("FECHA_FIN", todas ? null : rango[1]);
            parameters.put("EXPORTAR_TODAS", todas);
            parameters.put("ID_USUARIO", idUsuario);
            String alcanceUsuario = idUsuario != null ? "" : " (todos los usuarios)";
            parameters.put("RANGO", (todas
                    ? "Todas las proformas registradas"
                    : String.format("Del %s al %s", fechaIni, fechaFin)) + alcanceUsuario);

            JasperReport report = JasperCompileManager.compileReport(template);
            JasperPrint print = JasperFillManager.fillReport(report, parameters, connection);

            JRXlsxExporter exporter = new JRXlsxExporter();
            exporter.setExporterInput(new SimpleExporterInput(print));
            exporter.setExporterOutput(new SimpleOutputStreamExporterOutput(output));

            SimpleXlsxReportConfiguration configuration = new SimpleXlsxReportConfiguration();
            configuration.setDetectCellType(true);
            configuration.setRemoveEmptySpaceBetweenRows(true);
            configuration.setWhitePageBackground(false);
            configuration.setOnePagePerSheet(false);
            configuration.setSheetNames(new String[] { "Proformas" });
            exporter.setConfiguration(configuration);
            exporter.exportReport();

            return output.toByteArray();
        } catch (JRException e) {
            log.error("No fue posible generar el reporte Excel de proformas: {}", e.getMessage());
            throw new ReportGenerationException("No fue posible generar el reporte Excel de proformas", e);
        } catch (SQLException e) {
            log.error("No fue posible consultar las proformas para el reporte: {}", e.getMessage());
            throw new xyz.pangosoft.dtodo.error.exceptions.SQLException(
                    "No fue posible consultar las proformas para el reporte", e);
        } catch (IOException e) {
            log.error("No fue posible leer la plantilla del reporte de proformas: {}", e.getMessage());
            throw new ReportGenerationException("No fue posible leer la plantilla del reporte de proformas", e);
        }
    }

    /**
     * Valida si existe una proforma registrada con el mismo numero
     * @param noProforma String que representa el numero de proforma
     * @return boolean
     * */
    protected boolean proformaExists(String noProforma) throws NotFoundException {
        return (proformaRepository.findProformaByNoProforma(noProforma).isPresent());
    }

}
