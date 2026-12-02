-- =============================================================
-- V5 · Jefe: directorio de clientes (sección D del Módulo 3)
-- =============================================================

-- Cada vez que el jefe desactiva o reactiva a alguien, sube su versión de sesión: las sesiones abiertas antes
-- (con otra versión) dejan de valer y hay que volver a entrar. Así reactivar no revive una sesión vieja.
ALTER TABLE usuarios ADD COLUMN version_sesion INTEGER NOT NULL DEFAULT 0;

-- Mismo formato que proveedores. Por ahora es un directorio; el fiado (si el dueño lo decide) se apoyará aquí.
CREATE TABLE clientes (
    id       INTEGER PRIMARY KEY AUTOINCREMENT,
    nombre   TEXT    NOT NULL COLLATE NOCASE UNIQUE,
    telefono TEXT    NOT NULL DEFAULT '',
    notas    TEXT    NOT NULL DEFAULT '',
    activo   INTEGER NOT NULL DEFAULT 1
);
