-- ============================================================
-- V17 · 1.2.3: qué pantallas dejó desglosadas cada quien
-- Cada pantalla abre con lo esencial. Un renglón aquí = ese usuario pidió «Ver más» en esa pantalla y no la ha recogido
-- ============================================================
CREATE TABLE desgloses_usuario (
    usuario_id INTEGER NOT NULL REFERENCES usuarios (id) ON DELETE CASCADE,
    clave      TEXT    NOT NULL,
    PRIMARY KEY (usuario_id, clave)
);
