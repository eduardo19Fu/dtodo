-- Revierte 06_alter_compras_bodega_entrada.sql.
-- Antes de correrlo hay que resolver las compras cuyo lugar de entrada es una bodega (id_bodega NOT NULL),
-- porque id_sucursal vuelve a ser obligatorio. Para verlas:
--   SELECT id_compra, id_bodega FROM compras WHERE id_bodega IS NOT NULL;
ALTER TABLE compras
    DROP CONSTRAINT IF EXISTS chk_compra_un_lugar_entrada,
    DROP FOREIGN KEY IF EXISTS fk_compra_bodega;
DROP INDEX IF EXISTS idx_compra_bodega ON compras;
ALTER TABLE compras
    DROP COLUMN IF EXISTS id_bodega,
    MODIFY id_sucursal INT NOT NULL;
