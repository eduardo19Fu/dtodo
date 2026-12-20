-- Bultos del empaque digital (pedido de David, noviembre 2026): un bulto (caja) lleva lo empacado de uno o varios pedidos del mismo cliente.
-- Aditivo. Se aplica una sola vez, después del script 26 y antes de desplegar el jar.
--
--   bultos           Un bulto por cliente. El número es el del día para ese cliente (la etiqueta dice «Bulto 2 de 5»).
--   bultos_detalle   Lo que lleva el bulto: unidades de una línea de empaque (que ya sabe de qué pedido viene).
CREATE TABLE bultos (
    id_bulto BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_cliente INT NOT NULL,
    id_sucursal INT NULL,
    numero INT NOT NULL,
    id_usuario INT NOT NULL,
    fecha_creacion DATETIME NOT NULL,
    INDEX idx_bultos_cliente (id_cliente, fecha_creacion),
    CONSTRAINT fk_bultos_cliente FOREIGN KEY (id_cliente) REFERENCES clientes(id_cliente),
    CONSTRAINT fk_bultos_usuario FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario)
);

CREATE TABLE bultos_detalle (
    id_bulto_detalle BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_bulto BIGINT NOT NULL,
    id_empaque_detalle BIGINT NOT NULL,
    cantidad INT NOT NULL,
    INDEX idx_bultos_detalle_empaque (id_empaque_detalle),
    CONSTRAINT fk_bultos_detalle_bulto FOREIGN KEY (id_bulto) REFERENCES bultos(id_bulto),
    CONSTRAINT fk_bultos_detalle_empaque FOREIGN KEY (id_empaque_detalle) REFERENCES empaques_detalle(id_empaque_detalle)
);
