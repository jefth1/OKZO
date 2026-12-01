-- =============================================================
-- V4 · Jefe: inventario (sección C del Módulo 3)
-- =============================================================

-- Las entradas de mercancía guardan a cuánto se compró cada unidad y a quién: sirve para el historial
-- y para la ganancia estimada de los reportes. En ventas, devoluciones y ajustes quedan en NULL.
ALTER TABLE movimientos_inventario ADD COLUMN costo_unitario_centavos INTEGER
    CHECK (costo_unitario_centavos IS NULL OR costo_unitario_centavos >= 0);
ALTER TABLE movimientos_inventario ADD COLUMN proveedor_id INTEGER REFERENCES proveedores (id);

-- El historial general se lee del más reciente al más antiguo
CREATE INDEX idx_movimientos_fecha ON movimientos_inventario (fecha);
