-- Conteo de inventario, etapa 2. Ejecutar después de 01 y antes de desplegar el jar. Es aditivo y se puede repetir.
-- Los tipos AJUSTE_ENTRADA / AJUSTE_SALIDA de bodega caben en movimientos_bodega.tipo_movimiento (VARCHAR).
CREATE TABLE IF NOT EXISTS conteos_inventario (
    id_conteo BIGINT AUTO_INCREMENT PRIMARY KEY,
    tipo_ubicacion VARCHAR(10) NOT NULL,
    id_sucursal INT NULL,
    id_bodega INT NULL,
    estado VARCHAR(15) NOT NULL,
    alcance VARCHAR(10) NOT NULL,
    descripcion_alcance VARCHAR(200) NOT NULL,
    id_referencia_alcance INT NULL,
    fecha_corte DATETIME NOT NULL,
    fecha_cierre DATETIME NULL,
    observaciones VARCHAR(500),
    id_usuario_abre INT NOT NULL,
    id_usuario_cierra INT NULL,
    CONSTRAINT fk_conteo_sucursal FOREIGN KEY (id_sucursal) REFERENCES sucursales(id_sucursal),
    CONSTRAINT fk_conteo_bodega FOREIGN KEY (id_bodega) REFERENCES bodegas(id_bodega),
    CONSTRAINT fk_conteo_usuario_abre FOREIGN KEY (id_usuario_abre) REFERENCES usuarios(id_usuario),
    CONSTRAINT fk_conteo_usuario_cierra FOREIGN KEY (id_usuario_cierra) REFERENCES usuarios(id_usuario)
);

CREATE TABLE IF NOT EXISTS conteos_inventario_detalle (
    id_detalle BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_conteo BIGINT NOT NULL,
    id_producto INT NOT NULL,
    existencia_corte INT NOT NULL,
    cantidad_contada INT NULL,
    existencia_al_contar INT NULL,
    fecha_conteo DATETIME NULL,
    id_usuario_conteo INT NULL,
    diferencia INT NULL,
    costo_unitario DECIMAL(10,2) NULL,
    incluido BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uk_conteo_producto UNIQUE (id_conteo, id_producto),
    CONSTRAINT fk_conteo_detalle_conteo FOREIGN KEY (id_conteo) REFERENCES conteos_inventario(id_conteo),
    CONSTRAINT fk_conteo_detalle_producto FOREIGN KEY (id_producto) REFERENCES productos(id_producto),
    CONSTRAINT fk_conteo_detalle_usuario FOREIGN KEY (id_usuario_conteo) REFERENCES usuarios(id_usuario)
);
