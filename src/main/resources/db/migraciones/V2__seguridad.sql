-- =============================================================
-- OKZO · V2 Seguridad
-- 1) El bloqueo por intentos fallidos se guarda en la base de datos:
--    reiniciar la app ya no lo borra.
-- 2) Bitácora de auditoría para eventos sensibles (nunca guarda PIN, contraseñas ni hashes).
--    Las fechas se guardan en hora local de la tienda ('AAAA-MM-DD HH:MM:SS').
-- Nota: los scripts se separan por punto y coma; no usar ese carácter dentro de textos.
-- =============================================================

ALTER TABLE usuarios ADD COLUMN intentos_fallidos INTEGER NOT NULL DEFAULT 0;

-- Fin del bloqueo en milisegundos desde 1970 (NULL = sin bloqueo)
ALTER TABLE usuarios ADD COLUMN bloqueado_hasta INTEGER;

CREATE TABLE bitacora (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    fecha      TEXT    NOT NULL DEFAULT (datetime('now', 'localtime')),
    usuario_id INTEGER REFERENCES usuarios (id),
    evento     TEXT    NOT NULL,
    detalle    TEXT    NOT NULL DEFAULT ''
);

CREATE INDEX idx_bitacora_fecha ON bitacora (fecha);
