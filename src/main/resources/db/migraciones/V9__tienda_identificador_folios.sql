-- =============================================================
-- V9 · Restauración (1.0.1 · G1c): identificador de la tienda y folio mínimo
-- =============================================================

-- Identificador permanente de la tienda: una copia de otra tienda no se restaura encima de esta.
-- Lo recibe la tienda existente al actualizar y la nueva al registrarse (disparador).
ALTER TABLE tienda ADD COLUMN identificador TEXT;
UPDATE tienda SET identificador = lower(hex(randomblob(16))) WHERE identificador IS NULL;

CREATE TRIGGER tienda_identificador_alta AFTER INSERT ON tienda WHEN NEW.identificador IS NULL
BEGIN
    UPDATE tienda SET identificador = lower(hex(randomblob(16))) WHERE id = NEW.id;
END;

-- Folio mínimo del siguiente cobro: al restaurar una copia nunca se repite un folio ya entregado
-- (el siguiente folio es el mayor entre este mínimo y el último folio + 1).
ALTER TABLE tienda ADD COLUMN folio_minimo INTEGER NOT NULL DEFAULT 1 CHECK (folio_minimo >= 1);
