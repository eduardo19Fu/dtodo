-- Conteo de inventario, etapa 1. Ejecutar antes de desplegar el jar (ddl-auto=none). Se puede ejecutar varias veces.
-- movimientos_producto.tipo_movimiento es un ENUM de MySQL: se agregan AJUSTE_ENTRADA y AJUSTE_SALIDA.
SET @tipo_actual = (SELECT COLUMN_TYPE FROM information_schema.COLUMNS
                     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'movimientos_producto' AND COLUMN_NAME = 'tipo_movimiento');
SET @tipo_nuevo = @tipo_actual;
SET @tipo_nuevo = IF(LEFT(@tipo_nuevo, 5) <> 'enum(' OR LOCATE('''AJUSTE_ENTRADA''', @tipo_nuevo) > 0, @tipo_nuevo,
                     CONCAT(SUBSTRING(@tipo_nuevo, 1, CHAR_LENGTH(@tipo_nuevo) - 1), ',''AJUSTE_ENTRADA'')'));
SET @tipo_nuevo = IF(LEFT(@tipo_nuevo, 5) <> 'enum(' OR LOCATE('''AJUSTE_SALIDA''', @tipo_nuevo) > 0, @tipo_nuevo,
                     CONCAT(SUBSTRING(@tipo_nuevo, 1, CHAR_LENGTH(@tipo_nuevo) - 1), ',''AJUSTE_SALIDA'')'));
SET @ampliar = IF(@tipo_nuevo = @tipo_actual, 'SELECT 1',
                  CONCAT('ALTER TABLE movimientos_producto MODIFY tipo_movimiento ', @tipo_nuevo, ' NULL'));
PREPARE ampliar_tipos FROM @ampliar;
EXECUTE ampliar_tipos;
DEALLOCATE PREPARE ampliar_tipos;
