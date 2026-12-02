-- Empaque digital de pedidos (pedido de David, noviembre 2026).
-- Aditivo. Se aplica una sola vez, antes de desplegar el jar (el verificador de esquema lo exige).
--
--   empaques            Un empaque por pedido: lo abre bodega cuando el pedido está «Listo para empaque» y se cierra al terminar.
--                       Al cerrarlo se descuenta el inventario, la proforma queda con lo empacado y el pedido pasa a «Empacado».
--   empaques_detalle    Una fila por línea del pedido: lo pedido, lo empacado, el motivo del faltante y una copia de la línea para poder
--                       restaurarla si el empaque se reabre (una línea sin nada empacado sale de la proforma).
--
-- movimientos_producto.tipo_movimiento es un ENUM de MySQL: se agregan EMPAQUE_PEDIDO (salida) y ANULACION_EMPAQUE_PEDIDO (reingreso).
SET @tipo_actual = (SELECT COLUMN_TYPE FROM information_schema.COLUMNS
                     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'movimientos_producto' AND COLUMN_NAME = 'tipo_movimiento');
SET @tipo_nuevo = @tipo_actual;
SET @tipo_nuevo = IF(LEFT(@tipo_nuevo, 5) <> 'enum(' OR LOCATE('''EMPAQUE_PEDIDO''', @tipo_nuevo) > 0, @tipo_nuevo,
                     CONCAT(SUBSTRING(@tipo_nuevo, 1, CHAR_LENGTH(@tipo_nuevo) - 1), ',''EMPAQUE_PEDIDO'')'));
SET @tipo_nuevo = IF(LEFT(@tipo_nuevo, 5) <> 'enum(' OR LOCATE('''ANULACION_EMPAQUE_PEDIDO''', @tipo_nuevo) > 0, @tipo_nuevo,
                     CONCAT(SUBSTRING(@tipo_nuevo, 1, CHAR_LENGTH(@tipo_nuevo) - 1), ',''ANULACION_EMPAQUE_PEDIDO'')'));
SET @ampliar = IF(@tipo_nuevo = @tipo_actual, 'SELECT 1',
                  CONCAT('ALTER TABLE movimientos_producto MODIFY tipo_movimiento ', @tipo_nuevo, ' NULL'));
PREPARE ampliar_tipos FROM @ampliar;
EXECUTE ampliar_tipos;
DEALLOCATE PREPARE ampliar_tipos;

CREATE TABLE empaques (
    id_empaque BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_proforma BIGINT NOT NULL,
    id_sucursal INT NULL,
    estado VARCHAR(10) NOT NULL,
    id_usuario_abre INT NOT NULL,
    fecha_apertura DATETIME NOT NULL,
    id_usuario_cierra INT NULL,
    fecha_cierre DATETIME NULL,
    id_usuario_reabre INT NULL,
    fecha_reapertura DATETIME NULL,
    motivo_reapertura VARCHAR(500) NULL,
    INDEX idx_empaques_proforma (id_proforma, estado),
    CONSTRAINT fk_empaques_usuario_abre FOREIGN KEY (id_usuario_abre) REFERENCES usuarios(id_usuario),
    CONSTRAINT fk_empaques_usuario_cierra FOREIGN KEY (id_usuario_cierra) REFERENCES usuarios(id_usuario),
    CONSTRAINT fk_empaques_usuario_reabre FOREIGN KEY (id_usuario_reabre) REFERENCES usuarios(id_usuario)
);

CREATE TABLE empaques_detalle (
    id_empaque_detalle BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_empaque BIGINT NOT NULL,
    id_detalle BIGINT NOT NULL,
    id_producto INT NOT NULL,
    cantidad_pedida INT NOT NULL,
    cantidad_empacada INT NOT NULL DEFAULT 0,
    cantidad_descontada INT NOT NULL DEFAULT 0,
    motivo_faltante VARCHAR(20) NULL,
    observacion_faltante VARCHAR(255) NULL,
    linea_eliminada TINYINT(1) NOT NULL DEFAULT 0,
    descuento FLOAT NULL,
    nuevo_precio_venta DECIMAL(14,4) NULL,
    sub_total DECIMAL(14,2) NULL,
    sub_total_descuento DECIMAL(14,2) NULL,
    precio_unitario DECIMAL(12,2) NULL,
    tipo_descuento VARCHAR(30) NULL,
    porcentaje_sugerido DECIMAL(10,4) NULL,
    observacion_linea VARCHAR(255) NULL,
    CONSTRAINT fk_empaques_detalle_empaque FOREIGN KEY (id_empaque) REFERENCES empaques(id_empaque),
    CONSTRAINT fk_empaques_detalle_producto FOREIGN KEY (id_producto) REFERENCES productos(id_producto)
);
