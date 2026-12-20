-- Despachos y devoluciones de bodega: además del costo (que solo ve el administrador) se guarda el precio de venta
-- que tenía el producto al momento del movimiento, para que todos los roles vean el valor a precio de venta.
-- Las filas ya existentes se completan con el precio de venta ACTUAL del producto (el histórico no se guardaba).
-- Se puede ejecutar más de una vez.
ALTER TABLE despachos_bodega_detalle
    ADD COLUMN IF NOT EXISTS precio_venta DECIMAL(10,2) NULL AFTER sub_total,
    ADD COLUMN IF NOT EXISTS sub_total_venta DECIMAL(12,2) NULL AFTER precio_venta;
ALTER TABLE despachos_bodega
    ADD COLUMN IF NOT EXISTS total_venta DECIMAL(12,2) NULL AFTER total;
ALTER TABLE devoluciones_bodega_detalle
    ADD COLUMN IF NOT EXISTS precio_venta DECIMAL(10,2) NULL AFTER sub_total,
    ADD COLUMN IF NOT EXISTS sub_total_venta DECIMAL(12,2) NULL AFTER precio_venta;
ALTER TABLE devoluciones_bodega
    ADD COLUMN IF NOT EXISTS total_venta DECIMAL(12,2) NULL AFTER total;

UPDATE despachos_bodega_detalle dd
  JOIN productos p ON p.id_producto = dd.id_producto
   SET dd.precio_venta = COALESCE(p.precio_venta, 0),
       dd.sub_total_venta = COALESCE(p.precio_venta, 0) * dd.cantidad
 WHERE dd.precio_venta IS NULL;
UPDATE despachos_bodega d
   SET d.total_venta = COALESCE((SELECT SUM(dd.sub_total_venta) FROM despachos_bodega_detalle dd
                                  WHERE dd.id_despacho = d.id_despacho), 0)
 WHERE d.total_venta IS NULL;

UPDATE devoluciones_bodega_detalle dd
  JOIN productos p ON p.id_producto = dd.id_producto
   SET dd.precio_venta = COALESCE(p.precio_venta, 0),
       dd.sub_total_venta = COALESCE(p.precio_venta, 0) * dd.cantidad
 WHERE dd.precio_venta IS NULL;
UPDATE devoluciones_bodega d
   SET d.total_venta = COALESCE((SELECT SUM(dd.sub_total_venta) FROM devoluciones_bodega_detalle dd
                                  WHERE dd.id_devolucion = d.id_devolucion), 0)
 WHERE d.total_venta IS NULL;
