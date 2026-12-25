-- ============================================================
-- V16 · 1.2.2: precio de mayoreo y artículo común
-- ============================================================
-- Precio de mayoreo de un producto (NULL = no tiene). En Caja se aplica al renglón elegido
ALTER TABLE productos ADD COLUMN precio_mayoreo_centavos INTEGER
    CHECK (precio_mayoreo_centavos IS NULL OR precio_mayoreo_centavos > 0);

-- Artículo común: lo que se vende sin estar en el catálogo, con el nombre y el precio que escribe el cajero. Los renglones
-- necesitan un producto: es uno solo, oculto, que se crea la primera vez que se usa. No lleva existencia
ALTER TABLE productos ADD COLUMN comun INTEGER NOT NULL DEFAULT 0 CHECK (comun IN (0, 1));

-- Los cajeros que ya existían pueden usar los dos (como un cajero nuevo). El jefe se los puede quitar
INSERT INTO permisos_usuario (usuario_id, permiso)
SELECT id, 'PRECIO_LIBRE' FROM usuarios WHERE rol = 'TRABAJADOR';
