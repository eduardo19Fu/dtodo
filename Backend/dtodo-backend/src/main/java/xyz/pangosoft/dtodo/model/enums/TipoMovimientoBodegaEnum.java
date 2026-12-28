package xyz.pangosoft.dtodo.model.enums;

/**
 * Tipos de movimiento que puede registrar una bodega sobre sus existencias.
 *
 * <p>Cada tipo indica si suma o resta existencias, de modo que el servicio de inventario de bodega no
 * necesita un {@code switch} por tipo para calcular el nuevo saldo.</p>
 */
public enum TipoMovimientoBodegaEnum {

    /** Ingreso manual de un producto a la bodega. */
    INGRESO(true),
    /** Carga masiva de existencias (clonado desde otra sucursal o bodega, o archivo Excel). */
    IMPORTACION(true),
    /** Reintegro de un despacho cancelado antes de ser aprobado. */
    ANULACION_DESPACHO(true),
    /** Reducción manual de existencias (merma, daño, ajuste). */
    REDUCCION(false),
    /** Retiro del producto del inventario de la bodega; descuenta toda la existencia restante. */
    ELIMINACION(false),
    /** Salida de producto hacia una sucursal o hacia otra bodega mediante un despacho. */
    DESPACHO(false),
    /** Ingreso de producto desde otra bodega cuando se aprueba un despacho cuyo destino es esta bodega. */
    INGRESO_DESPACHO(true),
    /** Salida del producto que ingresó por un despacho entre bodegas que luego se revirtió. */
    REVERSION_DESPACHO(false),
    /** Ingreso de producto devuelto por una sucursal cuando un administrador aprueba la devolución. */
    INGRESO_DEVOLUCION(true),
    /** Ingreso de producto por una compra cuyo lugar de entrada es esta bodega. */
    INGRESO_COMPRA(true),
    /** Salida del producto que ingresó por una compra a bodega que luego se anuló. */
    ANULACION_COMPRA(false),
    /** Sobrante encontrado en un conteo de inventario. */
    AJUSTE_ENTRADA(true),
    /** Faltante encontrado en un conteo de inventario. */
    AJUSTE_SALIDA(false);

    private final boolean incrementaStock;

    TipoMovimientoBodegaEnum(boolean incrementaStock) {
        this.incrementaStock = incrementaStock;
    }

    public boolean incrementaStock() {
        return incrementaStock;
    }
}
