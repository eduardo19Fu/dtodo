-- Comisión por venta en tienda (pedido de David, noviembre 2026).
-- Aditivo. Se aplica una sola vez, antes de desplegar el jar (el verificador de esquema lo exige).
--
--   usuarios.comision_tienda              Casilla por usuario: solo quien la tiene activa cobra como colaborador de tienda.
--   comisiones_tienda_config              Porcentaje vigente (la fila más reciente) con historial de quién y cuándo lo cambió.
--   comisiones_tienda_liquidaciones       Lo liquidado por trimestre y beneficiario (colaborador o vendedor de ruta). No se recalcula.
--   comisiones_tienda_deshechas           Constancia de cada trimestre que el administrador reabrió, con motivo y resumen.
ALTER TABLE usuarios ADD COLUMN comision_tienda TINYINT(1) NOT NULL DEFAULT 0;

CREATE TABLE comisiones_tienda_config (
    id_config INT AUTO_INCREMENT PRIMARY KEY,
    porcentaje DECIMAL(5,2) NOT NULL,
    id_usuario INT NULL,
    motivo VARCHAR(500) NULL,
    fecha DATETIME NOT NULL,
    CONSTRAINT fk_comision_tienda_config_usuario FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario)
);
INSERT INTO comisiones_tienda_config (porcentaje, id_usuario, motivo, fecha) VALUES (0.50, NULL, 'Porcentaje inicial', NOW());

CREATE TABLE comisiones_tienda_liquidaciones (
    id_liquidacion BIGINT AUTO_INCREMENT PRIMARY KEY,
    anio INT NOT NULL,
    trimestre INT NOT NULL,
    id_beneficiario INT NOT NULL,
    rol VARCHAR(20) NOT NULL,
    facturado DECIMAL(14,2) NOT NULL,
    notas_credito DECIMAL(14,2) NOT NULL DEFAULT 0,
    base DECIMAL(14,2) NOT NULL,
    porcentaje DECIMAL(5,2) NOT NULL,
    comision DECIMAL(14,2) NOT NULL,
    id_usuario INT NOT NULL,
    fecha DATETIME NOT NULL,
    CONSTRAINT uq_comision_tienda_liquidacion UNIQUE (anio, trimestre, id_beneficiario, rol),
    CONSTRAINT fk_comision_tienda_liq_beneficiario FOREIGN KEY (id_beneficiario) REFERENCES usuarios(id_usuario),
    CONSTRAINT fk_comision_tienda_liq_usuario FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario)
);

CREATE TABLE comisiones_tienda_deshechas (
    id_deshecha BIGINT AUTO_INCREMENT PRIMARY KEY,
    anio INT NOT NULL,
    trimestre INT NOT NULL,
    id_usuario INT NOT NULL,
    motivo VARCHAR(500) NOT NULL,
    resumen VARCHAR(4000) NULL,
    fecha DATETIME NOT NULL,
    CONSTRAINT fk_comision_tienda_deshecha_usuario FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario)
);
