package xyz.pangosoft.dtodo.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import xyz.pangosoft.dtodo.dto.ColaboradorTiendaDto;
import xyz.pangosoft.dtodo.dto.ComisionTiendaDto;
import xyz.pangosoft.dtodo.dto.ComisionTiendaDto.Detalle;
import xyz.pangosoft.dtodo.dto.ComisionTiendaDto.Fila;
import xyz.pangosoft.dtodo.dto.ConfigComisionTiendaDto;
import xyz.pangosoft.dtodo.error.exceptions.ReglaNegocioException;
import xyz.pangosoft.dtodo.model.ComisionTiendaConfig;
import xyz.pangosoft.dtodo.model.ComisionTiendaDeshecha;
import xyz.pangosoft.dtodo.model.ComisionTiendaLiquidacion;
import xyz.pangosoft.dtodo.model.Factura;
import xyz.pangosoft.dtodo.model.NotaCredito;
import xyz.pangosoft.dtodo.model.Proforma;
import xyz.pangosoft.dtodo.model.Ruta;
import xyz.pangosoft.dtodo.model.Usuario;
import xyz.pangosoft.dtodo.model.enums.EstadoNotaCreditoEnum;
import xyz.pangosoft.dtodo.model.enums.TipoDocumentoOrigenEnum;
import xyz.pangosoft.dtodo.repository.IComisionTiendaConfigRepository;
import xyz.pangosoft.dtodo.repository.IComisionTiendaDeshechaRepository;
import xyz.pangosoft.dtodo.repository.IComisionTiendaLiquidacionRepository;
import xyz.pangosoft.dtodo.repository.IFacturaRepository;
import xyz.pangosoft.dtodo.repository.INotaCreditoRepository;
import xyz.pangosoft.dtodo.repository.IProformaRepository;
import xyz.pangosoft.dtodo.repository.IUsuarioRepository;
import xyz.pangosoft.dtodo.service.IAmbitoVendedorService;
import xyz.pangosoft.dtodo.service.IComisionTiendaService;
import xyz.pangosoft.dtodo.service.IProformaAuditoriaService;
import xyz.pangosoft.dtodo.service.IUsuarioService;

@Service
@RequiredArgsConstructor
public class ComisionTiendaServiceImpl implements IComisionTiendaService {

    static final String COLABORADOR = "COLABORADOR";
    static final String VENDEDOR_RUTA = "VENDEDOR_RUTA";
    static final int ANIO_MINIMO = 2020;
    private static final ZoneId ZONA = ZoneId.systemDefault();
    private static final BigDecimal CIEN = new BigDecimal("100");

    private final IFacturaRepository facturaRepository;
    private final INotaCreditoRepository notaCreditoRepository;
    private final IProformaRepository proformaRepository;
    private final IUsuarioRepository usuarioRepository;
    private final IUsuarioService usuarioService;
    private final IComisionTiendaConfigRepository configRepository;
    private final IComisionTiendaLiquidacionRepository liquidacionRepository;
    private final IComisionTiendaDeshechaRepository deshechaRepository;
    private final IAmbitoVendedorService ambito;
    private final IProformaAuditoriaService auditoria;

    // ------------------------------------------------------------------------------------------ avance

    @Transactional(readOnly = true)
    @Override
    public ComisionTiendaDto avance(int anio, int trimestre) {
        validar(anio, trimestre);
        LocalDate desde = inicio(anio, trimestre);
        LocalDate hastaExclusivo = desde.plusMonths(3);
        ComisionTiendaDto dto = new ComisionTiendaDto();
        dto.setAnio(anio);
        dto.setTrimestre(trimestre);
        dto.setDesde(desde);
        dto.setHasta(hastaExclusivo.minusDays(1));
        dto.setTrimestreTerminado(!LocalDate.now().isBefore(hastaExclusivo));

        List<ComisionTiendaLiquidacion> liquidadas = liquidacionRepository.findByAnioAndTrimestre(anio, trimestre);
        BigDecimal porcentaje = liquidadas.isEmpty() ? porcentajeVigente() : liquidadas.get(0).getPorcentaje();
        dto.setPorcentaje(porcentaje);

        List<Movimiento> movimientos = movimientos(desde, hastaExclusivo);
        dto.setDetalle(movimientos.stream().map(m -> aDetalle(m, porcentaje)).collect(Collectors.toList()));
        dto.setFilas(filas(movimientos, porcentaje));

        if (!liquidadas.isEmpty()) {
            dto.setLiquidado(true);
            dto.setFechaLiquidacion(liquidadas.get(0).getFecha());
            dto.setLiquidadoPor(nombre(liquidadas.get(0).getUsuario()));
            dto.setFilas(liquidadas.stream().map(ComisionTiendaServiceImpl::aFila)
                    .sorted(Comparator.comparing(Fila::getNombre).thenComparing(Fila::getRol)).collect(Collectors.toList()));
        }
        for (Fila fila : dto.getFilas()) {
            dto.setTotalComision(dto.getTotalComision().add(fila.getComision()));
            // Cada factura tiene un solo colaborador: sumar solo esas filas evita contar dos veces lo que también gana el vendedor de ruta.
            if (COLABORADOR.equals(fila.getRol())) {
                dto.setTotalFacturado(dto.getTotalFacturado().add(fila.getFacturado()));
                dto.setTotalNotasCredito(dto.getTotalNotasCredito().add(fila.getNotasCredito()));
            }
        }
        return dto;
    }

    /** Lo que cuenta en el período: las facturas vigentes (suman) y las notas de crédito emitidas (restan), una fila por beneficiario. */
    List<Movimiento> movimientos(LocalDate desde, LocalDate hastaExclusivo) {
        List<Movimiento> movimientos = new ArrayList<>();
        List<Factura> facturas = facturaRepository.vigentesEntre(fecha(desde), fecha(hastaExclusivo));
        Map<Long, Proforma> origenes = new HashMap<>();
        List<Long> idsOrigen = facturas.stream().map(Factura::getIdProformaOrigen).filter(Objects::nonNull).distinct()
                .collect(Collectors.toList());
        if (!idsOrigen.isEmpty()) {
            proformaRepository.findAllById(idsOrigen).forEach(proforma -> origenes.put(proforma.getIdProforma(), proforma));
        }
        for (Factura factura : facturas) {
            Proforma origen = factura.getIdProformaOrigen() == null ? null : origenes.get(factura.getIdProformaOrigen());
            Usuario[] beneficiarios = beneficiarios(factura, origen);
            if (beneficiarios != null && factura.getTotal() != null) {
                agregar(movimientos, "FACTURA", documento(factura), aFecha(factura.getFecha()), cliente(factura),
                        factura.getTotal().setScale(2, RoundingMode.HALF_UP), beneficiarios);
            }
        }
        List<NotaCredito> notas = notaCreditoRepository.findByEstadoNotAndFechaCreacionGreaterThanEqualAndFechaCreacionLessThan(
                EstadoNotaCreditoEnum.ANULADO, desde.atStartOfDay(), hastaExclusivo.atStartOfDay());
        for (NotaCredito nota : notas) {
            Factura factura = facturaDe(nota);
            if (factura == null || nota.getTotal() == null) {
                continue;
            }
            Proforma origen = factura.getIdProformaOrigen() == null ? null
                    : proformaRepository.findById(factura.getIdProformaOrigen()).orElse(null);
            Usuario[] beneficiarios = beneficiarios(factura, origen);
            if (beneficiarios != null) {
                agregar(movimientos, "NOTA_CREDITO", "Nota de crédito " + nota.getIdNotaCredito(),
                        nota.getFechaCreacion() == null ? null : nota.getFechaCreacion().toLocalDate(), cliente(factura),
                        nota.getTotal().setScale(2, RoundingMode.HALF_UP).negate(), beneficiarios);
            }
        }
        return movimientos;
    }

    private Factura facturaDe(NotaCredito nota) {
        if (nota.getTipoDocumentoOrigen() == TipoDocumentoOrigenEnum.FACTURA) {
            if (nota.getCorrelativoFacturaSat() == null || nota.getSerieFacturaSat() == null) {
                return null;
            }
            return facturaRepository.findFacturaByCorrelativoSatAndSerieSat(nota.getCorrelativoFacturaSat(), nota.getSerieFacturaSat())
                    .orElse(null);
        }
        if (nota.getNoProforma() == null) {
            return null;
        }
        Optional<Proforma> proforma = proformaRepository.findProformaByNoProforma(nota.getNoProforma());
        return proforma.flatMap(p -> facturaRepository.findFirstByIdProformaOrigenAndEstado_EstadoNot(p.getIdProforma(), "ANULADO"))
                .orElse(null);
    }

    /**
     * Quién gana por una factura: el colaborador que registró la venta (el usuario del pedido de origen, o de la factura si es de
     * mostrador), solo si tiene la comisión activa, y el vendedor de ruta del cliente si es otra persona. Nulo si nadie cobra.
     */
    static Usuario[] beneficiarios(Factura factura, Proforma origen) {
        Usuario colaborador = origen != null && origen.getUsuario() != null ? origen.getUsuario() : factura.getUsuario();
        if (colaborador == null || !colaborador.isComisionTienda()) {
            return null;
        }
        Usuario vendedor = null;
        if (factura.getCliente() != null && factura.getCliente().getRuta() != null) {
            Ruta ruta = factura.getCliente().getRuta();
            vendedor = ruta.getVendedor();
        }
        if (vendedor != null && Objects.equals(vendedor.getIdUsuario(), colaborador.getIdUsuario())) {
            vendedor = null;
        }
        return new Usuario[] { colaborador, vendedor };
    }

    private static void agregar(List<Movimiento> movimientos, String tipo, String documento, LocalDate fecha, String cliente,
            BigDecimal monto, Usuario[] beneficiarios) {
        movimientos.add(new Movimiento(tipo, documento, fecha, cliente, monto, beneficiarios[0], COLABORADOR));
        if (beneficiarios[1] != null) {
            movimientos.add(new Movimiento(tipo, documento, fecha, cliente, monto, beneficiarios[1], VENDEDOR_RUTA));
        }
    }

    private static List<Fila> filas(List<Movimiento> movimientos, BigDecimal porcentaje) {
        Map<String, Fila> filas = new LinkedHashMap<>();
        for (Movimiento movimiento : movimientos) {
            Fila fila = filas.computeIfAbsent(movimiento.beneficiario.getIdUsuario() + "/" + movimiento.rol, clave -> {
                Fila nueva = new Fila();
                nueva.setIdUsuario(movimiento.beneficiario.getIdUsuario());
                nueva.setNombre(nombre(movimiento.beneficiario));
                nueva.setRol(movimiento.rol);
                return nueva;
            });
            if ("FACTURA".equals(movimiento.tipo)) {
                fila.setFacturado(fila.getFacturado().add(movimiento.monto));
                fila.setDocumentos(fila.getDocumentos() + 1);
            } else {
                fila.setNotasCredito(fila.getNotasCredito().add(movimiento.monto.negate()));
            }
        }
        for (Fila fila : filas.values()) {
            fila.setBase(fila.getFacturado().subtract(fila.getNotasCredito()));
            fila.setComision(comision(fila.getBase(), porcentaje));
        }
        return filas.values().stream().sorted(Comparator.comparing(Fila::getNombre).thenComparing(Fila::getRol))
                .collect(Collectors.toList());
    }

    private static Fila aFila(ComisionTiendaLiquidacion liquidacion) {
        Fila fila = new Fila();
        fila.setIdUsuario(liquidacion.getBeneficiario().getIdUsuario());
        fila.setNombre(nombre(liquidacion.getBeneficiario()));
        fila.setRol(liquidacion.getRol());
        fila.setFacturado(liquidacion.getFacturado());
        fila.setNotasCredito(liquidacion.getNotasCredito());
        fila.setBase(liquidacion.getBase());
        fila.setComision(liquidacion.getComision());
        return fila;
    }

    private static Detalle aDetalle(Movimiento movimiento, BigDecimal porcentaje) {
        Detalle detalle = new Detalle();
        detalle.setIdUsuario(movimiento.beneficiario.getIdUsuario());
        detalle.setBeneficiario(nombre(movimiento.beneficiario));
        detalle.setRol(movimiento.rol);
        detalle.setTipo(movimiento.tipo);
        detalle.setDocumento(movimiento.documento);
        detalle.setFecha(movimiento.fecha);
        detalle.setCliente(movimiento.cliente);
        detalle.setMonto(movimiento.monto);
        detalle.setComision(comision(movimiento.monto, porcentaje));
        return detalle;
    }

    static BigDecimal comision(BigDecimal base, BigDecimal porcentaje) {
        return base.multiply(porcentaje).divide(CIEN, 2, RoundingMode.HALF_UP);
    }

    // ------------------------------------------------------------------------------------------ liquidar

    @Transactional
    @Override
    public ComisionTiendaDto liquidar(int anio, int trimestre) {
        ComisionTiendaDto avance = avance(anio, trimestre);
        if (!avance.isTrimestreTerminado()) {
            throw new ReglaNegocioException("El trimestre " + trimestre + " de " + anio + " todavía no termina: solo se liquida un trimestre terminado.");
        }
        if (avance.isLiquidado()) {
            throw new ReglaNegocioException("El trimestre " + trimestre + " de " + anio + " ya está liquidado.");
        }
        if (avance.getFilas().isEmpty()) {
            throw new ReglaNegocioException("No hay comisiones de tienda que liquidar en ese trimestre.");
        }
        Usuario quien = usuarioActual();
        LocalDateTime ahora = LocalDateTime.now();
        List<ComisionTiendaLiquidacion> liquidaciones = new ArrayList<>();
        for (Fila fila : avance.getFilas()) {
            liquidaciones.add(ComisionTiendaLiquidacion.builder().anio(anio).trimestre(trimestre)
                    .beneficiario(usuarioService.findById(fila.getIdUsuario())).rol(fila.getRol()).facturado(fila.getFacturado())
                    .notasCredito(fila.getNotasCredito()).base(fila.getBase()).porcentaje(avance.getPorcentaje())
                    .comision(fila.getComision()).usuario(quien).fecha(ahora).build());
        }
        liquidacionRepository.saveAll(liquidaciones);
        return avance(anio, trimestre);
    }

    @Transactional
    @Override
    public ComisionTiendaDto deshacer(int anio, int trimestre, String motivo) {
        validar(anio, trimestre);
        if (!liquidacionRepository.existsByAnioAndTrimestre(anio, trimestre)) {
            throw new ReglaNegocioException("El trimestre " + trimestre + " de " + anio + " no está liquidado.");
        }
        String motivoLimpio = auditoria.motivoObligatorio(motivo, "reabrir un trimestre liquidado de la comisión de tienda");
        ComisionTiendaDto antes = avance(anio, trimestre);
        String resumen = antes.getFilas().stream()
                .map(f -> f.getNombre() + " (" + f.getRol() + "): Q" + f.getComision().toPlainString())
                .collect(Collectors.joining("; "));
        deshechaRepository.save(ComisionTiendaDeshecha.builder().anio(anio).trimestre(trimestre).usuario(usuarioActual())
                .motivo(motivoLimpio).resumen(resumen.length() > 4000 ? resumen.substring(0, 4000) : resumen)
                .fecha(LocalDateTime.now()).build());
        liquidacionRepository.deleteByAnioAndTrimestre(anio, trimestre);
        liquidacionRepository.flush();
        return avance(anio, trimestre);
    }

    // ------------------------------------------------------------------------------------------ porcentaje

    @Transactional(readOnly = true)
    @Override
    public ConfigComisionTiendaDto configuracion() {
        ConfigComisionTiendaDto dto = new ConfigComisionTiendaDto();
        dto.setPorcentaje(porcentajeVigente());
        dto.setHistorial(configRepository.findAllByOrderByFechaDescIdConfigDesc().stream()
                .map(c -> new ConfigComisionTiendaDto.Cambio(c.getPorcentaje(), nombre(c.getUsuario()), c.getMotivo(), c.getFecha()))
                .collect(Collectors.toList()));
        return dto;
    }

    @Transactional
    @Override
    public ConfigComisionTiendaDto guardarPorcentaje(BigDecimal porcentaje, String motivo) {
        if (porcentaje == null || porcentaje.signum() <= 0 || porcentaje.compareTo(CIEN) > 0) {
            throw new ReglaNegocioException("El porcentaje debe ser mayor que 0 y no pasar de 100.");
        }
        BigDecimal nuevo = porcentaje.setScale(2, RoundingMode.HALF_UP);
        if (nuevo.compareTo(porcentajeVigente()) != 0) {
            configRepository.save(ComisionTiendaConfig.builder().porcentaje(nuevo).usuario(usuarioActual())
                    .motivo(auditoria.motivoOpcional(motivo)).fecha(LocalDateTime.now()).build());
        }
        return configuracion();
    }

    BigDecimal porcentajeVigente() {
        return configRepository.findFirstByOrderByFechaDescIdConfigDesc().map(ComisionTiendaConfig::getPorcentaje)
                .orElse(new BigDecimal("0.50"));
    }

    // ------------------------------------------------------------------------------------------ colaboradores

    @Transactional(readOnly = true)
    @Override
    public List<ColaboradorTiendaDto> colaboradores() {
        return usuarioRepository.findAll().stream().filter(Usuario::isEnabled).map(ComisionTiendaServiceImpl::aColaborador)
                .sorted(Comparator.comparing(ColaboradorTiendaDto::getNombre, String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toList());
    }

    @Transactional
    @Override
    public ColaboradorTiendaDto marcarColaborador(int idUsuario, boolean activo) {
        Usuario usuario = usuarioService.findById(idUsuario);
        usuario.setComisionTienda(activo);
        return aColaborador(usuarioRepository.save(usuario));
    }

    private static ColaboradorTiendaDto aColaborador(Usuario usuario) {
        return new ColaboradorTiendaDto(usuario.getIdUsuario(), nombre(usuario), usuario.getUsuario(), usuario.isComisionTienda());
    }

    // ------------------------------------------------------------------------------------------ apoyo

    private static void validar(int anio, int trimestre) {
        if (anio < ANIO_MINIMO || anio > LocalDate.now().getYear() + 1) {
            throw new ReglaNegocioException("Elija un año entre " + ANIO_MINIMO + " y " + (LocalDate.now().getYear() + 1) + ".");
        }
        if (trimestre < 1 || trimestre > 4) {
            throw new ReglaNegocioException("El trimestre debe ser de 1 a 4.");
        }
    }

    static LocalDate inicio(int anio, int trimestre) {
        return LocalDate.of(anio, (trimestre - 1) * 3 + 1, 1);
    }

    private Usuario usuarioActual() {
        Integer idUsuario = ambito.idUsuarioActual();
        if (idUsuario == null) {
            throw new ReglaNegocioException("No se pudo identificar al usuario de la sesión.");
        }
        return usuarioService.findById(idUsuario);
    }

    private static Date fecha(LocalDate fecha) {
        return Date.from(fecha.atStartOfDay(ZONA).toInstant());
    }

    private static LocalDate aFecha(Date fecha) {
        return fecha == null ? null : new java.sql.Timestamp(fecha.getTime()).toLocalDateTime().toLocalDate();
    }

    private static String documento(Factura factura) {
        if (factura.getSerieSat() != null && factura.getCorrelativoSat() != null) {
            return factura.getSerieSat() + "-" + factura.getCorrelativoSat();
        }
        return factura.getNoFactura() == null ? "Factura " + factura.getIdFactura() : "Factura " + factura.getNoFactura();
    }

    private static String cliente(Factura factura) {
        return factura.getCliente() == null ? "" : factura.getCliente().getNombre();
    }

    static String nombre(Usuario usuario) {
        if (usuario == null) {
            return "";
        }
        String nombre = ((usuario.getPrimerNombre() == null ? "" : usuario.getPrimerNombre()) + " "
                + (usuario.getApellido() == null ? "" : usuario.getApellido())).trim();
        return nombre.isEmpty() && usuario.getUsuario() != null ? usuario.getUsuario() : nombre;
    }

    /** Una factura o nota de crédito que cuenta para un beneficiario. */
    static final class Movimiento {
        final String tipo;
        final String documento;
        final LocalDate fecha;
        final String cliente;
        final BigDecimal monto;
        final Usuario beneficiario;
        final String rol;

        Movimiento(String tipo, String documento, LocalDate fecha, String cliente, BigDecimal monto, Usuario beneficiario, String rol) {
            this.tipo = tipo;
            this.documento = documento;
            this.fecha = fecha;
            this.cliente = cliente;
            this.monto = monto;
            this.beneficiario = beneficiario;
            this.rol = rol;
        }
    }
}
