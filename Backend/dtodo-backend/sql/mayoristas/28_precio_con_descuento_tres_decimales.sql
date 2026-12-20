-- Precio con descuento a tres decimales (Q0.50 con 33 % queda en Q0.335).
-- Aditivo e idempotente: solo ensancha la columna que guarda el precio unitario con descuento de la línea de proforma, para que
-- no lo redondee a centavos (el importe de la línea ya se guarda a centavos). Se aplica antes de desplegar el jar.
ALTER TABLE proformas_detalle MODIFY COLUMN nuevo_precio_venta DECIMAL(14,4) NULL;
