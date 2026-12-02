-- =============================================================
-- V5 · Jefe: directorio de clientes (sección D del Módulo 3)
-- =============================================================

-- Mismo formato que proveedores. Por ahora es un directorio; el fiado (si el dueño lo decide) se apoyará aquí.
CREATE TABLE clientes (
    id       INTEGER PRIMARY KEY AUTOINCREMENT,
    nombre   TEXT    NOT NULL COLLATE NOCASE UNIQUE,
    telefono TEXT    NOT NULL DEFAULT '',
    notas    TEXT    NOT NULL DEFAULT '',
    activo   INTEGER NOT NULL DEFAULT 1
);
