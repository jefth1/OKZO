-- =============================================================
-- V12 · 1.0.1 · G3c: productos que da de alta un cajero, por aprobar
-- =============================================================

-- Un producto que dio de alta un cajero queda por aprobar: se ve en Productos e Inventario, pero Caja no lo vende
-- hasta que el jefe revise su precio, unidad y si es bebida alcohólica
ALTER TABLE productos ADD COLUMN por_aprobar INTEGER NOT NULL DEFAULT 0 CHECK (por_aprobar IN (0, 1));

-- Quién lo propuso, cuándo y la mercancía que llegó con el alta. La cantidad queda pendiente, sin movimiento: entra
-- como ENTRADA al aprobar, cuando el jefe ya confirmó la unidad. Se guarda la unidad en que se capturó, así el jefe
-- la revisa si la cambia. La fila se borra al aprobar.
CREATE TABLE altas_pendientes (
    producto_id             INTEGER PRIMARY KEY REFERENCES productos (id),
    usuario_id              INTEGER NOT NULL REFERENCES usuarios (id),
    fecha                   TEXT    NOT NULL,
    unidad                  TEXT    NOT NULL CHECK (unidad IN ('PIEZA', 'KG')),
    cantidad                INTEGER NOT NULL DEFAULT 0 CHECK (cantidad >= 0),
    costo_unitario_centavos INTEGER CHECK (costo_unitario_centavos IS NULL OR costo_unitario_centavos > 0),
    proveedor_id            INTEGER REFERENCES proveedores (id)
);
