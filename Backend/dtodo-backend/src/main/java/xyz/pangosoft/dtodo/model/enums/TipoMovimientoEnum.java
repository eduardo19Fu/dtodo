package xyz.pangosoft.dtodo.model.enums;

/** Tipos de movimiento de inventario de una sucursal. Cada tipo indica si suma o resta existencias. */
public enum TipoMovimientoEnum {
    VENTA(false),
    ENTRADA(true),
    SALIDA(false),
    COMPRA(true),
    ANULACION_FACTURA(true),
    ELIMINAR_COMPRA(false),
    ANULACION_NOTA(true),
    ENTREGA_PRODUCTO_NOTA(false),
    /** Salida por la entrega de un pedido mayorista al cliente. */
    ENTREGA_PROFORMA(false),
    /** Reingreso por anular una entrega de pedido mayorista. */
    ANULACION_ENTREGA_PROFORMA(true),
    /** Reingreso al inventario de lo que un cliente devuelve de un pedido mayorista. */
    DEVOLUCION_CLIENTE(true),
    /** Salida del inventario de lo que había reingresado por una devolución de cliente que se anuló. */
    ANULACION_DEVOLUCION_CLIENTE(false),
    /** Salida del inventario de lo que bodega empacó para un pedido mayorista (al cerrar el empaque). */
    EMPAQUE_PEDIDO(false),
    /** Reingreso al inventario de lo que se había descontado al cerrar un empaque que se reabrió. */
    ANULACION_EMPAQUE_PEDIDO(true),
    /** Corrección que aumenta la existencia (ajuste manual o stock inicial). */
    AJUSTE_ENTRADA(true),
    /** Corrección que disminuye la existencia. */
    AJUSTE_SALIDA(false);

    private final boolean incrementaStock;

    TipoMovimientoEnum(boolean incrementaStock) {
        this.incrementaStock = incrementaStock;
    }

    public boolean incrementaStock() {
        return incrementaStock;
    }
}
