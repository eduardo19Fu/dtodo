package xyz.pangosoft.dtodo.service;

import java.time.LocalDate;
import java.util.List;

import xyz.pangosoft.dtodo.dto.AgregarBultoDto;
import xyz.pangosoft.dtodo.dto.EmpaqueDto;
import xyz.pangosoft.dtodo.dto.GuardarEmpaqueDto;
import xyz.pangosoft.dtodo.dto.NoDespachadoDto;

/**
 * Empaque digital de un pedido mayorista. Bodega abre el empaque cuando el pedido está «Listo para empaque», cuenta lo que empaca de cada
 * línea y lo cierra. Al cerrarlo se descuenta el inventario, la proforma queda con lo empacado (una línea sin nada empacado sale) y el
 * pedido pasa a «Empacado»; lo que falta queda registrado con su motivo. Reabrirlo (solo el administrador, con motivo) lo deshace
 * mientras el pedido no haya salido a ruta. Las reglas responden 422 (401 y 403 los reserva el interceptor del frontend).
 */
public interface IEmpaqueService {

    /** Abre el empaque del pedido, o devuelve el que ya tiene. */
    EmpaqueDto abrir(Long idProforma);

    /** El empaque vigente del pedido; {@code null} si todavía no se abre. */
    EmpaqueDto delPedido(Long idProforma);

    /** Guarda lo contado sin cerrar el empaque. */
    EmpaqueDto guardar(Long idEmpaque, GuardarEmpaqueDto cuenta);

    /** Fija cuántas cajas se estima que tendrá el pedido (el N de «Bulto n de N»); no puede ser menos que los bultos que ya hay. */
    EmpaqueDto fijarCajas(Long idEmpaque, Integer cajas);

    /** Pone unidades de una línea en el bulto abierto (lo crea si no hay uno): así se cuenta lo que se empaca. */
    EmpaqueDto agregarAlBulto(Long idEmpaque, AgregarBultoDto solicitud);

    /** Corrige cuántas unidades de una línea lleva un bulto (cero la quita del bulto). */
    EmpaqueDto fijarEnBulto(Long idEmpaque, Long idBulto, AgregarBultoDto solicitud);

    /** Cierra el bulto abierto: queda listo su etiqueta («Bulto n de N») y el siguiente producto abre otro bulto. */
    EmpaqueDto cerrarBulto(Long idEmpaque);

    /** Deshace el último bulto del empaque: lo que llevaba vuelve a quedar sin empacar. */
    EmpaqueDto eliminarBulto(Long idEmpaque, Long idBulto);

    /** Guarda los motivos de los faltantes y cierra el empaque. Lo empacado es lo que llevan los bultos. */
    EmpaqueDto cerrar(Long idEmpaque, GuardarEmpaqueDto cuenta);

    /** Deshace un empaque cerrado: devuelve el inventario, restaura la proforma y regresa el pedido a «Listo para empaque». */
    EmpaqueDto reabrir(Long idEmpaque, String motivo);

    /** Lo que no se despachó al cerrar los empaques del período (por fecha de cierre), con filtros opcionales de cliente y sucursal. */
    List<NoDespachadoDto> noDespachados(LocalDate desde, LocalDate hasta, Integer idCliente, Integer idSucursal);
}
