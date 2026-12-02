-- =============================================================
-- V8 · Ley seca: la base renueva la revisión (sección D, ronda 6)
-- =============================================================

-- V7 agregó la revisión, pero solo la renovaba esta app. Una copia vieja (anterior a V7) podía cambiar el motivo
-- sin tocarla. Desde aquí la renueva la BASE en cada alta o edición, la haga quien la haga.
-- Nota para el migrador: cada disparador debe terminar en una línea "END;" y no usar CASE … END en su cuerpo.
CREATE TRIGGER ley_seca_revision_alta AFTER INSERT ON dias_ley_seca
BEGIN
    UPDATE dias_ley_seca SET revision = lower(hex(randomblob(8))) WHERE fecha = NEW.fecha;
END;

CREATE TRIGGER ley_seca_revision_edicion AFTER UPDATE OF motivo ON dias_ley_seca
BEGIN
    UPDATE dias_ley_seca SET revision = lower(hex(randomblob(8))) WHERE fecha = NEW.fecha;
END;
