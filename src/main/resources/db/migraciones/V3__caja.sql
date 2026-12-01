-- =============================================================
-- OKZO · V3 Caja: catálogo, turnos, ventas, pagos, devoluciones,
-- inventario y reglas de venta de alcohol.
--
-- Convenciones (ver contexto/02-arquitectura.md):
--   * Dinero en centavos (INTEGER).
--   * Cantidades en milésimas de su unidad: 1 pieza = 1000, 1 kg = 1000 (gramos).
--   * Fechas en hora local de la tienda, texto 'AAAA-MM-DD HH:MM:SS'.
-- Nota: los scripts se separan por punto y coma; no usar ese carácter dentro de textos.
-- =============================================================

CREATE TABLE categorias (
    id     INTEGER PRIMARY KEY AUTOINCREMENT,
    nombre TEXT    NOT NULL COLLATE NOCASE UNIQUE,
    activa INTEGER NOT NULL DEFAULT 1
);

CREATE TABLE proveedores (
    id       INTEGER PRIMARY KEY AUTOINCREMENT,
    nombre   TEXT    NOT NULL COLLATE NOCASE UNIQUE,
    telefono TEXT    NOT NULL DEFAULT '',
    notas    TEXT    NOT NULL DEFAULT '',
    activo   INTEGER NOT NULL DEFAULT 1
);

-- codigo_barras es opcional (productos a granel suelen no tenerlo) pero único si existe
CREATE TABLE productos (
    id                 INTEGER PRIMARY KEY AUTOINCREMENT,
    codigo_barras      TEXT    UNIQUE,
    nombre             TEXT    NOT NULL,
    categoria_id       INTEGER REFERENCES categorias (id),
    proveedor_id       INTEGER REFERENCES proveedores (id),
    unidad             TEXT    NOT NULL CHECK (unidad IN ('PIEZA', 'KG')),
    precio_centavos    INTEGER NOT NULL CHECK (precio_centavos >= 0),
    costo_centavos     INTEGER NOT NULL DEFAULT 0 CHECK (costo_centavos >= 0),
    existencia         INTEGER NOT NULL DEFAULT 0,
    stock_minimo       INTEGER NOT NULL DEFAULT 0 CHECK (stock_minimo >= 0),
    es_alcohol         INTEGER NOT NULL DEFAULT 0,
    activo             INTEGER NOT NULL DEFAULT 1
);

CREATE INDEX idx_productos_nombre ON productos (nombre COLLATE NOCASE);

-- Turno de caja: fondo inicial, corte (esperado contra contado) y diferencia
CREATE TABLE turnos (
    id                 INTEGER PRIMARY KEY AUTOINCREMENT,
    abierto_por        INTEGER NOT NULL REFERENCES usuarios (id),
    abierto_en         TEXT    NOT NULL,
    fondo_centavos     INTEGER NOT NULL CHECK (fondo_centavos >= 0),
    cerrado_por        INTEGER REFERENCES usuarios (id),
    cerrado_en         TEXT,
    esperado_centavos  INTEGER,
    contado_centavos   INTEGER,
    diferencia_centavos INTEGER
);

-- Nunca dos turnos abiertos a la vez en la caja (la expresión constante hace único "el abierto")
CREATE UNIQUE INDEX idx_un_turno_abierto ON turnos ((1)) WHERE cerrado_en IS NULL;

-- Ventas pausadas, reanudadas y cobradas. El folio consecutivo se asigna solo al cobrar.
-- REANUDADA: la venta está en pantalla otra vez; sigue guardada para no perderse si la app se
-- cierra de golpe, y se resuelve (cobrar, pausar de nuevo o cancelar) en una sola transacción.
CREATE TABLE ventas (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    folio           INTEGER UNIQUE,
    turno_id        INTEGER NOT NULL REFERENCES turnos (id),
    usuario_id      INTEGER NOT NULL REFERENCES usuarios (id),
    estado          TEXT    NOT NULL CHECK (estado IN ('PAUSADA', 'REANUDADA', 'COBRADA')),
    nota            TEXT    NOT NULL DEFAULT '',
    creada_en       TEXT    NOT NULL,
    cobrada_en      TEXT,
    total_centavos  INTEGER NOT NULL DEFAULT 0 CHECK (total_centavos >= 0),
    cambio_centavos INTEGER NOT NULL DEFAULT 0 CHECK (cambio_centavos >= 0),
    -- Quién tiene en pantalla una venta REANUDADA ("instancia:aleatorio"); NULL en los demás estados
    toma            TEXT,
    CHECK ((estado = 'COBRADA') = (folio IS NOT NULL))
);

CREATE INDEX idx_ventas_turno ON ventas (turno_id, estado);
CREATE INDEX idx_ventas_cobrada_en ON ventas (cobrada_en);

-- Renglones con nombre y precio congelados al momento de agregarlos
CREATE TABLE venta_lineas (
    id                       INTEGER PRIMARY KEY AUTOINCREMENT,
    venta_id                 INTEGER NOT NULL REFERENCES ventas (id) ON DELETE CASCADE,
    renglon                  INTEGER NOT NULL,
    producto_id              INTEGER NOT NULL REFERENCES productos (id),
    nombre                   TEXT    NOT NULL,
    unidad                   TEXT    NOT NULL CHECK (unidad IN ('PIEZA', 'KG')),
    es_alcohol               INTEGER NOT NULL,
    cantidad                 INTEGER NOT NULL CHECK (cantidad > 0),
    precio_unitario_centavos INTEGER NOT NULL CHECK (precio_unitario_centavos >= 0),
    importe_centavos         INTEGER NOT NULL CHECK (importe_centavos >= 0)
);

CREATE INDEX idx_venta_lineas_venta ON venta_lineas (venta_id);

-- Pagos de una venta cobrada (pueden combinarse). En efectivo, monto = lo que entregó el cliente.
CREATE TABLE pagos (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    venta_id       INTEGER NOT NULL REFERENCES ventas (id),
    metodo         TEXT    NOT NULL CHECK (metodo IN ('EFECTIVO', 'TARJETA', 'TRANSFERENCIA')),
    monto_centavos INTEGER NOT NULL CHECK (monto_centavos > 0),
    referencia     TEXT    NOT NULL DEFAULT ''
);

CREATE INDEX idx_pagos_venta ON pagos (venta_id);

-- Devoluciones: siempre autorizadas por un jefe y reembolsadas en efectivo del turno abierto.
-- Un reembolso de $0.00 es válido: el resto de un granel cuyo importe ya se reembolsó por redondeo.
CREATE TABLE devoluciones (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    venta_id       INTEGER NOT NULL REFERENCES ventas (id),
    turno_id       INTEGER NOT NULL REFERENCES turnos (id),
    usuario_id     INTEGER NOT NULL REFERENCES usuarios (id),
    autorizo_id    INTEGER NOT NULL REFERENCES usuarios (id),
    creada_en      TEXT    NOT NULL,
    total_centavos INTEGER NOT NULL CHECK (total_centavos >= 0)
);

CREATE TABLE devolucion_lineas (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    devolucion_id    INTEGER NOT NULL REFERENCES devoluciones (id),
    venta_linea_id   INTEGER NOT NULL REFERENCES venta_lineas (id),
    cantidad         INTEGER NOT NULL CHECK (cantidad > 0),
    importe_centavos INTEGER NOT NULL CHECK (importe_centavos >= 0)
);

CREATE INDEX idx_devolucion_lineas_linea ON devolucion_lineas (venta_linea_id);

-- Historial de existencias: cada cambio de stock deja su movimiento (cantidad con signo)
CREATE TABLE movimientos_inventario (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    producto_id INTEGER NOT NULL REFERENCES productos (id),
    tipo        TEXT    NOT NULL CHECK (tipo IN ('VENTA', 'DEVOLUCION', 'ENTRADA', 'AJUSTE')),
    cantidad    INTEGER NOT NULL,
    referencia  TEXT    NOT NULL DEFAULT '',
    usuario_id  INTEGER NOT NULL REFERENCES usuarios (id),
    fecha       TEXT    NOT NULL
);

CREATE INDEX idx_movimientos_producto ON movimientos_inventario (producto_id, fecha);

-- Horario permitido de venta de alcohol (una fila). El jefe lo ajusta en Configuración.
-- El valor inicial es provisional: el dueño debe confirmarlo contra el reglamento municipal vigente.
CREATE TABLE regla_alcohol (
    id          INTEGER PRIMARY KEY CHECK (id = 1),
    hora_inicio TEXT NOT NULL,
    hora_fin    TEXT NOT NULL
);

INSERT INTO regla_alcohol (id, hora_inicio, hora_fin) VALUES (1, '10:00', '22:00');

-- Días de ley seca (sin venta de alcohol en todo el día)
CREATE TABLE dias_ley_seca (
    fecha  TEXT PRIMARY KEY,
    motivo TEXT NOT NULL DEFAULT ''
);

-- Jefe que autorizó un evento sensible (cancelación, devolución): por id, no por nombre
ALTER TABLE bitacora ADD COLUMN autorizo_id INTEGER REFERENCES usuarios (id);
