-- =============================================================
-- V7 · Ley seca: revisión de cada día (sección D, ronda 4)
-- =============================================================

-- Cambia cada vez que el día se agrega o se edita. «Quitar día» compara la revisión que el jefe confirmó con la
-- vigente: si otro jefe lo quitó y lo volvió a registrar (aunque sea con el mismo motivo), no se borra lo nuevo.
ALTER TABLE dias_ley_seca ADD COLUMN revision TEXT NOT NULL DEFAULT '';
UPDATE dias_ley_seca SET revision = lower(hex(randomblob(8)));
