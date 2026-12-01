-- =============================================================
-- OKZO · Esquema inicial (Módulo 1: Login)
-- Tienda, usuarios y apariencia de cada usuario.
-- Las tablas de productos, ventas y caja llegan en migraciones posteriores.
-- =============================================================

-- Datos generales de la tienda (una sola fila, id = 1)
CREATE TABLE tienda (
    id        INTEGER PRIMARY KEY CHECK (id = 1),
    nombre    TEXT    NOT NULL,
    creada_en TEXT    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Usuarios del sistema. hash_secreto guarda el hash BCrypt del PIN (cajero)
-- o de la contraseña (jefe); nunca el valor en texto plano.
CREATE TABLE usuarios (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    nombre       TEXT    NOT NULL COLLATE NOCASE UNIQUE,
    rol          TEXT    NOT NULL CHECK (rol IN ('TRABAJADOR', 'ADMINISTRADOR')),
    hash_secreto TEXT    NOT NULL,
    activo       INTEGER NOT NULL DEFAULT 1,
    creado_en    TEXT    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Apariencia elegida por cada usuario; se aplica al iniciar su sesión
CREATE TABLE apariencia_usuario (
    usuario_id   INTEGER PRIMARY KEY REFERENCES usuarios (id) ON DELETE CASCADE,
    estacion     TEXT NOT NULL,
    modo         TEXT NOT NULL,
    tamano_letra TEXT NOT NULL,
    densidad     TEXT NOT NULL,
    navegacion   TEXT NOT NULL,
    pantalla     TEXT NOT NULL
);
