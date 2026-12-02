-- =============================================================
-- V7 · Ley seca: revisión de cada día (sección D, ronda 4)
-- =============================================================

-- Cambia cada vez que el día se agrega o se edita. «Quitar día» compara la revisión que el jefe confirmó con la
-- vigente: si otro jefe lo quitó y lo volvió a registrar (aunque sea con el mismo motivo), no se borra lo nuevo.
ALTER TABLE dias_ley_seca ADD COLUMN revision TEXT NOT NULL DEFAULT '';
UPDATE dias_ley_seca SET revision = lower(hex(randomblob(8)));

-- La revisión la renueva la BASE en cada alta o edición, la haga quien la haga (también una copia vieja de la
-- app, anterior a V7, que no sabe de esta columna): así ninguna escritura deja la revisión igual.
CREATE TRIGGER ley_seca_revision_alta AFTER INSERT ON dias_ley_seca
BEGIN
    UPDATE dias_ley_seca SET revision = lower(hex(randomblob(8))) WHERE fecha = NEW.fecha;
END;

CREATE TRIGGER ley_seca_revision_edicion AFTER UPDATE OF motivo ON dias_ley_seca
BEGIN
    UPDATE dias_ley_seca SET revision = lower(hex(randomblob(8))) WHERE fecha = NEW.fecha;
END;
