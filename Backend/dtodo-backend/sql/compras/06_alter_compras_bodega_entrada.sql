-- Lugar de entrada de una compra: una sucursal O una bodega (mismo patrón que los traslados de despachos_bodega).
-- Es aditivo: las compras existentes conservan su sucursal y la nueva columna queda en NULL.
-- Se puede ejecutar más de una vez. Aplicar ANTES de desplegar el jar: VerificadorEsquema exige id_bodega.
ALTER TABLE compras
    MODIFY id_sucursal INT NULL,
    ADD COLUMN IF NOT EXISTS id_bodega INT NULL AFTER id_sucursal;

ALTER TABLE compras
    ADD CONSTRAINT fk_compra_bodega FOREIGN KEY IF NOT EXISTS (id_bodega) REFERENCES bodegas(id_bodega),
    ADD CONSTRAINT IF NOT EXISTS chk_compra_un_lugar_entrada CHECK ((id_sucursal IS NULL) <> (id_bodega IS NULL));

CREATE INDEX IF NOT EXISTS idx_compra_bodega ON compras(id_bodega);
