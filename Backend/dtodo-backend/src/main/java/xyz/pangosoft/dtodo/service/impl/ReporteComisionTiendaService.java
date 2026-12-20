package xyz.pangosoft.dtodo.service.impl;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import xyz.pangosoft.dtodo.dto.ComisionTiendaDto;
import xyz.pangosoft.dtodo.dto.ComisionTiendaDto.Detalle;
import xyz.pangosoft.dtodo.service.IComisionTiendaService;
import xyz.pangosoft.dtodo.util.ExcelTabla;
import xyz.pangosoft.dtodo.util.ExcelTabla.Columna;
import xyz.pangosoft.dtodo.util.PdfTabla;

/** Reporte de la comisión por venta en tienda de un trimestre: cada factura y nota de crédito que cuenta, por beneficiario. */
@Service
@RequiredArgsConstructor
public class ReporteComisionTiendaService {

    private static final DateTimeFormatter FECHA_VISIBLE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final IComisionTiendaService comisionTiendaService;

    public byte[] trimestre(int anio, int trimestre, String formato) {
        String formatoValido = ReporteMayoristasServiceImpl.validarFormato(formato);
        ComisionTiendaDto avance = comisionTiendaService.avance(anio, trimestre);
        String titulo = "Comisión por venta en tienda · Trimestre " + trimestre + " de " + anio;
        List<String> contexto = new ArrayList<>();
        contexto.add("Del " + FECHA_VISIBLE.format(avance.getDesde()) + " al " + FECHA_VISIBLE.format(avance.getHasta())
                + " · " + avance.getPorcentaje().stripTrailingZeros().toPlainString() + " % sobre lo facturado");
        contexto.add(avance.isLiquidado() ? "Trimestre liquidado" + (avance.getLiquidadoPor() == null ? "" : " por " + avance.getLiquidadoPor())
                : avance.isTrimestreTerminado() ? "Trimestre terminado, pendiente de liquidar" : "Avance del trimestre en curso (sin liquidar)");
        contexto.add("Facturado Q" + avance.getTotalFacturado().toPlainString() + " · Notas de crédito Q"
                + avance.getTotalNotasCredito().toPlainString() + " · Comisión Q" + avance.getTotalComision().toPlainString());
        List<Columna<Detalle>> columnas = columnas();
        if ("XLSX".equals(formatoValido)) {
            return ExcelTabla.generar("Comisión de tienda", titulo, contexto, columnas, avance.getDetalle());
        }
        return PdfTabla.generar(titulo, contexto, columnas, avance.getDetalle(), 18);
    }

    static List<Columna<Detalle>> columnas() {
        List<Columna<Detalle>> columnas = new ArrayList<>();
        columnas.add(Columna.texto("Beneficiario", 22, Detalle::getBeneficiario));
        columnas.add(Columna.texto("Rol", 12, d -> "VENDEDOR_RUTA".equals(d.getRol()) ? "Vendedor de ruta" : "Colaborador"));
        columnas.add(Columna.texto("Documento", 18, Detalle::getDocumento));
        columnas.add(Columna.fecha("Fecha", Detalle::getFecha));
        columnas.add(Columna.texto("Cliente", 26, Detalle::getCliente));
        columnas.add(Columna.dinero("Monto", Detalle::getMonto, true));
        columnas.add(Columna.dinero("Comisión", Detalle::getComision, true));
        return columnas;
    }
}
