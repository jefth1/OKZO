-- =============================================================
-- V13 · 1.1.0: días de visita, compras a proveedores y entradas y salidas de dinero
-- =============================================================

-- Días de la semana en que viene el proveedor, un bit por día: lunes = 1, martes = 2, miércoles = 4 … domingo = 64.
-- 0 = sin día fijo
ALTER TABLE proveedores ADD COLUMN dias_visita INTEGER NOT NULL DEFAULT 0 CHECK (dias_visita BETWEEN 0 AND 127);

-- Una compra a un proveedor. Puede no traer productos (en la caja solo se le pagó): se agregan después.
-- pago: CAJA = salió del cajón, FUERA = con otro dinero (del jefe, transferencia), PENDIENTE = queda a deber
CREATE TABLE compras (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    proveedor_id   INTEGER NOT NULL REFERENCES proveedores (id),
    usuario_id     INTEGER NOT NULL REFERENCES usuarios (id),
    fecha          TEXT    NOT NULL,
    total_centavos INTEGER NOT NULL CHECK (total_centavos > 0),
    pago           TEXT    NOT NULL CHECK (pago IN ('CAJA', 'FUERA', 'PENDIENTE')),
    pagada_en      TEXT,
    nota           TEXT    NOT NULL DEFAULT '',
    anulada_en     TEXT,
    anulada_por    INTEGER REFERENCES usuarios (id),
    CHECK ((pago = 'PENDIENTE') = (pagada_en IS NULL))
);

CREATE INDEX idx_compras_proveedor ON compras (proveedor_id, fecha);
CREATE INDEX idx_compras_fecha ON compras (fecha);

-- Dinero que entra o sale sin ser una venta ni una devolución: pago a proveedor, gasto, retiro, cambio…
-- turno_id NULL = no pasó por el cajón (no cuenta en ningún corte). Una compra pagada deja aquí su salida.
-- Sin CHECK sobre el concepto: una versión futura puede agregar conceptos sin reconstruir la tabla
CREATE TABLE movimientos_dinero (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    turno_id       INTEGER REFERENCES turnos (id),
    tipo           TEXT    NOT NULL CHECK (tipo IN ('ENTRADA', 'SALIDA')),
    concepto       TEXT    NOT NULL,
    monto_centavos INTEGER NOT NULL CHECK (monto_centavos > 0),
    detalle        TEXT    NOT NULL DEFAULT '',
    compra_id      INTEGER REFERENCES compras (id),
    usuario_id     INTEGER NOT NULL REFERENCES usuarios (id),
    fecha          TEXT    NOT NULL,
    anulado_en     TEXT,
    anulado_por    INTEGER REFERENCES usuarios (id)
);

CREATE INDEX idx_dinero_turno ON movimientos_dinero (turno_id);
CREATE INDEX idx_dinero_fecha ON movimientos_dinero (fecha);
CREATE INDEX idx_dinero_compra ON movimientos_dinero (compra_id);

-- La entrada de mercancía sabe de qué compra es y cuánto se pagó por ella. importe_compra NULL = no fue una compra
-- con costo conocido (inventario inicial de un producto, o una entrada sin costo): no cuenta como dinero invertido
ALTER TABLE movimientos_inventario ADD COLUMN compra_id INTEGER REFERENCES compras (id);
ALTER TABLE movimientos_inventario ADD COLUMN importe_compra_centavos INTEGER
    CHECK (importe_compra_centavos IS NULL OR importe_compra_centavos > 0);

CREATE INDEX idx_movimientos_proveedor ON movimientos_inventario (proveedor_id, fecha);
CREATE INDEX idx_movimientos_compra ON movimientos_inventario (compra_id);

-- Las entradas que ya se habían registrado con costo cuentan como compras desde el primer día. El «Alta del
-- producto» (lo que ya había en la tienda) no
UPDATE movimientos_inventario
SET importe_compra_centavos = (cantidad * costo_unitario_centavos + 500) / 1000
WHERE tipo = 'ENTRADA' AND cantidad > 0 AND costo_unitario_centavos > 0 AND referencia LIKE 'Entrada%'
  AND (cantidad * costo_unitario_centavos + 500) / 1000 > 0;

-- Los cajeros que ya existían reciben el permiso nuevo, igual que uno nuevo, y el jefe ve el aviso para revisarlo
INSERT INTO permisos_usuario (usuario_id, permiso)
SELECT id, 'MOVER_DINERO' FROM usuarios WHERE rol = 'TRABAJADOR';
UPDATE tienda SET revisar_permisos = 1 WHERE EXISTS (SELECT 1 FROM usuarios WHERE rol = 'TRABAJADOR');
