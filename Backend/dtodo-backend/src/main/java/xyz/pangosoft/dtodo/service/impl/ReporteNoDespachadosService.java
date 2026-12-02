package xyz.pangosoft.dtodo.service.impl;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import xyz.pangosoft.dtodo.dto.NoDespachadoDto;
import xyz.pangosoft.dtodo.model.enums.MotivoFaltanteEnum;
import xyz.pangosoft.dtodo.service.IEmpaqueService;
import xyz.pangosoft.dtodo.util.ExcelTabla;
import xyz.pangosoft.dtodo.util.ExcelTabla.Columna;
import xyz.pangosoft.dtodo.util.PdfTabla;

/** Reporte de lo que no se despachó al cerrar los empaques: pedido, cliente, ruta, producto, cantidades y motivo. */
@Service
@RequiredArgsConstructor
public class ReporteNoDespachadosService {

    private static final DateTimeFormatter FECHA_VISIBLE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final IEmpaqueService empaqueService;

    public byte[] generar(LocalDate desde, LocalDate hasta, Integer idCliente, Integer idSucursal, String formato) {
        String formatoValido = ReporteMayoristasServiceImpl.validarFormato(formato);
        List<NoDespachadoDto> filas = empaqueService.noDespachados(desde, hasta, idCliente, idSucursal);
        List<String> contexto = new ArrayList<>();
        contexto.add("Período: " + (desde == null ? "desde el inicio" : "del " + FECHA_VISIBLE.format(desde)) + " "
                + (hasta == null ? "hasta hoy" : "al " + FECHA_VISIBLE.format(hasta)));
        contexto.add(filas.size() + (filas.size() == 1 ? " producto no despachado" : " productos no despachados")
                + " · " + filas.stream().mapToInt(NoDespachadoDto::getFaltante).sum() + " unidades");
        List<Columna<NoDespachadoDto>> columnas = columnas();
        if ("XLSX".equals(formatoValido)) {
            return ExcelTabla.generar("No despachados", "Productos no despachados", contexto, columnas, filas);
        }
        return PdfTabla.generar("Productos no despachados", contexto, columnas, filas, 18);
    }

    static List<Columna<NoDespachadoDto>> columnas() {
        List<Columna<NoDespachadoDto>> columnas = new ArrayList<>();
        columnas.add(Columna.fechaHora("Cierre del empaque", NoDespachadoDto::getFechaCierre));
        columnas.add(Columna.texto("Pedido", 10, NoDespachadoDto::getNoProforma));
        columnas.add(Columna.texto("Cliente", 24, NoDespachadoDto::getCliente));
        columnas.add(Columna.texto("Ruta", 14, NoDespachadoDto::getRuta));
        columnas.add(Columna.texto("Producto", 26, NoDespachadoDto::getProducto));
        columnas.add(Columna.entero("Pedido", NoDespachadoDto::getCantidadPedida, true));
        columnas.add(Columna.entero("Empacado", NoDespachadoDto::getCantidadEmpacada, true));
        columnas.add(Columna.entero("Faltó", NoDespachadoDto::getFaltante, true));
        columnas.add(Columna.texto("Motivo", 20, f -> motivo(f.getMotivo()) + (f.getObservacion() == null ? "" : ": " + f.getObservacion())));
        return columnas;
    }

    static String motivo(MotivoFaltanteEnum motivo) {
        if (motivo == null) {
            return "";
        }
        switch (motivo) {
            case SIN_EXISTENCIA:
                return "Sin existencia";
            case DANADO:
                return "Dañado";
            case NO_ENCONTRADO:
                return "No se encontró";
            default:
                return "Otro";
        }
    }
}
