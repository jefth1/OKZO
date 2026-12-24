-- =============================================================
-- V14 · 1.2.0: venta por paquete, fiado y ticket impreso
-- =============================================================

-- Otra forma de vender un producto por pieza: el six, la caja, la cajetilla. Tiene su precio y puede tener su propio
-- código de barras. No tiene existencia: al venderlo salen sus piezas del mismo inventario
CREATE TABLE paquetes (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    producto_id     INTEGER NOT NULL REFERENCES productos (id),
    nombre          TEXT    NOT NULL,
    piezas          INTEGER NOT NULL CHECK (piezas BETWEEN 2 AND 999),
    precio_centavos INTEGER NOT NULL CHECK (precio_centavos > 0),
    codigo_barras   TEXT    UNIQUE
);

CREATE INDEX idx_paquetes_producto ON paquetes (producto_id);

-- piezas = cuántas piezas del producto lleva cada unidad del renglón (1 = se vendió la pieza). Se congela con el
-- renglón, igual que el nombre y el precio. costo_unitario_centavos sigue siendo el costo de UNA pieza
ALTER TABLE venta_lineas ADD COLUMN paquete_id INTEGER REFERENCES paquetes (id) ON DELETE SET NULL;
ALTER TABLE venta_lineas ADD COLUMN piezas INTEGER NOT NULL DEFAULT 1 CHECK (piezas > 0);

-- Fiado es una forma de pago más. SQLite no cambia un CHECK: se rehace la tabla con los mismos datos
CREATE TABLE pagos_v14 (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    venta_id       INTEGER NOT NULL REFERENCES ventas (id),
    metodo         TEXT    NOT NULL CHECK (metodo IN ('EFECTIVO', 'TARJETA', 'TRANSFERENCIA', 'FIADO')),
    monto_centavos INTEGER NOT NULL CHECK (monto_centavos > 0),
    referencia     TEXT    NOT NULL DEFAULT ''
);
INSERT INTO pagos_v14 (id, venta_id, metodo, monto_centavos, referencia)
SELECT id, venta_id, metodo, monto_centavos, referencia FROM pagos;
DROP TABLE pagos;
ALTER TABLE pagos_v14 RENAME TO pagos;
CREATE INDEX idx_pagos_venta ON pagos (venta_id);

-- A quién se le fía lo decide el jefe, con o sin límite (NULL = sin límite)
ALTER TABLE clientes ADD COLUMN fiado INTEGER NOT NULL DEFAULT 0 CHECK (fiado IN (0, 1));
ALTER TABLE clientes ADD COLUMN limite_fiado_centavos INTEGER
    CHECK (limite_fiado_centavos IS NULL OR limite_fiado_centavos > 0);

-- La libreta: cada renglón cambia lo que debe un cliente. monto con signo: positivo = debe más, negativo = debe menos.
-- Lo que debe es la suma de los renglones sin anular.
-- turno_id = turno en que se registró (NULL si la caja estaba cerrada). dinero_id = la entrada de dinero de un abono
CREATE TABLE fiado (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    cliente_id     INTEGER NOT NULL REFERENCES clientes (id),
    tipo           TEXT    NOT NULL CHECK (tipo IN ('VENTA', 'ABONO', 'DEVOLUCION', 'AJUSTE')),
    monto_centavos INTEGER NOT NULL CHECK (monto_centavos <> 0),
    venta_id       INTEGER REFERENCES ventas (id),
    dinero_id      INTEGER REFERENCES movimientos_dinero (id),
    turno_id       INTEGER REFERENCES turnos (id),
    metodo         TEXT    NOT NULL DEFAULT '',
    detalle        TEXT    NOT NULL DEFAULT '',
    usuario_id     INTEGER NOT NULL REFERENCES usuarios (id),
    fecha          TEXT    NOT NULL,
    anulado_en     TEXT
);

CREATE INDEX idx_fiado_cliente ON fiado (cliente_id, id);
CREATE INDEX idx_fiado_venta ON fiado (venta_id);
CREATE INDEX idx_fiado_turno ON fiado (turno_id);

-- De una devolución, cuánto bajó de lo que debía el cliente (no salió del cajón)
ALTER TABLE devoluciones ADD COLUMN a_fiado_centavos INTEGER NOT NULL DEFAULT 0
    CHECK (a_fiado_centavos BETWEEN 0 AND total_centavos);

-- Ticket impreso. Sin impresora no se imprime nada (como hasta la 1.1.0)
CREATE TABLE ajustes_ticket (
    id          INTEGER PRIMARY KEY CHECK (id = 1),
    impresora   TEXT,
    papel       TEXT    NOT NULL DEFAULT 'MM80',
    automatico  INTEGER NOT NULL DEFAULT 1 CHECK (automatico IN (0, 1)),
    abre_cajon  INTEGER NOT NULL DEFAULT 0 CHECK (abre_cajon IN (0, 1)),
    sin_acentos INTEGER NOT NULL DEFAULT 0 CHECK (sin_acentos IN (0, 1)),
    encabezado  TEXT    NOT NULL DEFAULT '',
    pie         TEXT    NOT NULL DEFAULT '¡Gracias por su compra!'
);
INSERT INTO ajustes_ticket (id) VALUES (1);

-- Los cajeros que ya existían reciben el permiso nuevo, igual que uno nuevo (solo pueden fiar a quien el jefe
-- autorice), y el jefe ve el aviso para revisarlo
INSERT INTO permisos_usuario (usuario_id, permiso)
SELECT id, 'FIADO' FROM usuarios WHERE rol = 'TRABAJADOR';
UPDATE tienda SET revisar_permisos = 1 WHERE EXISTS (SELECT 1 FROM usuarios WHERE rol = 'TRABAJADOR');
