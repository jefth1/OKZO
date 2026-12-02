-- =============================================================
-- V6 · Jefe: reportes y cortes (sección E del Módulo 3)
-- =============================================================

-- Costo del producto al momento de cobrar: la ganancia estimada de Reportes usa el costo de ESE día, no el
-- de hoy (si el costo sube, las ventas viejas no cambian de ganancia). NULL en ventas anteriores a V6: los
-- reportes usan entonces el costo actual del producto.
ALTER TABLE venta_lineas ADD COLUMN costo_unitario_centavos INTEGER CHECK (costo_unitario_centavos >= 0);

-- Los reportes filtran devoluciones y turnos por fecha
CREATE INDEX idx_devoluciones_creada_en ON devoluciones (creada_en);
CREATE INDEX idx_turnos_abierto_en ON turnos (abierto_en);
