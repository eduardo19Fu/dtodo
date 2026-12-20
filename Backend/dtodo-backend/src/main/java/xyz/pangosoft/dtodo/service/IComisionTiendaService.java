package xyz.pangosoft.dtodo.service;

import java.math.BigDecimal;
import java.util.List;

import xyz.pangosoft.dtodo.dto.ColaboradorTiendaDto;
import xyz.pangosoft.dtodo.dto.ComisionTiendaDto;
import xyz.pangosoft.dtodo.dto.ConfigComisionTiendaDto;

/**
 * Comisión por venta en tienda. Cada trimestre de calendario se toma lo facturado (facturas vigentes) por los pedidos y ventas de
 * mostrador que registra un colaborador con la comisión activa; el colaborador y el vendedor de ruta del cliente ganan el mismo
 * porcentaje (0.5 % por defecto). Las notas de crédito restan en el trimestre en que se emiten. Las ventas de tienda no cuentan
 * para las metas anuales. Las reglas responden 422 (401 y 403 los reserva el interceptor del frontend).
 */
public interface IComisionTiendaService {

    /** Lo que suma cada beneficiario en el trimestre; si ya se liquidó, lo liquidado. */
    ComisionTiendaDto avance(int anio, int trimestre);

    /** Guarda lo del trimestre. Solo cuando el trimestre terminó y no se ha liquidado. */
    ComisionTiendaDto liquidar(int anio, int trimestre);

    /** Reabre un trimestre liquidado, con motivo obligatorio, y deja constancia. */
    ComisionTiendaDto deshacer(int anio, int trimestre, String motivo);

    ConfigComisionTiendaDto configuracion();

    /** Cambia el porcentaje vigente; no altera los trimestres ya liquidados. */
    ConfigComisionTiendaDto guardarPorcentaje(BigDecimal porcentaje, String motivo);

    /** Los usuarios activos y si cobran la comisión de tienda. */
    List<ColaboradorTiendaDto> colaboradores();

    ColaboradorTiendaDto marcarColaborador(int idUsuario, boolean activo);
}
