-- Los bultos se arman durante el empaque (feedback del cliente, diciembre 2026): cada producto que se empaca entra al bulto abierto, al cerrar
-- la caja sale su etiqueta «n de N» y se abre la siguiente. Aditivo; se aplica después del script 29 y antes de desplegar el jar.
--
--   empaques.cajas_estimadas   Cuántas cajas se calcula que tendrá el pedido (N de «n de N»); se corrige si cambia.
--   bultos.id_empaque          El empaque del que sale el bulto (nulo en los bultos armados con la pantalla anterior).
--   bultos.estado              ABIERTO mientras se llena la caja; CERRADO cuando se imprime su etiqueta.
--   bultos.total_etiqueta      El N con que se imprimió la etiqueta, para avisar si hay que reimprimirla.
ALTER TABLE empaques ADD COLUMN cajas_estimadas INT NULL;

ALTER TABLE bultos
    ADD COLUMN id_empaque BIGINT NULL,
    ADD COLUMN estado VARCHAR(10) NOT NULL DEFAULT 'CERRADO',
    ADD COLUMN total_etiqueta INT NULL,
    ADD INDEX idx_bultos_empaque (id_empaque),
    ADD CONSTRAINT fk_bultos_empaque FOREIGN KEY (id_empaque) REFERENCES empaques(id_empaque);
