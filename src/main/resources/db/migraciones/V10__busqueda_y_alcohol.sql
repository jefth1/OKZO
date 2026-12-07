-- =============================================================
-- V10 · 1.0.1 · G2d: búsqueda F2 en SQLite y horario de alcohol confirmado
-- =============================================================

-- Nombre sin acentos y en minúsculas ("Café ÁGUILA" → "cafe aguila"), para que la búsqueda F2 filtre en SQLite: el
-- LIKE de SQLite solo ignora mayúsculas en ASCII. Lo escribe el DAO al dar de alta o editar, y las filas existentes
-- (y las que se escriban por fuera de la app) se rellenan al abrir la base (Migraciones.rellenarNombresDeBusqueda).
ALTER TABLE productos ADD COLUMN nombre_busqueda TEXT;
-- Las filas pendientes de rellenar (casi nunca hay): la búsqueda las revisa aparte sin recorrer la tabla
CREATE INDEX productos_sin_nombre_busqueda ON productos (id) WHERE nombre_busqueda IS NULL;

-- El horario de alcohol se vende solo después de que el jefe lo confirma (con el reglamento de su municipio).
-- Una tienda que actualiza desde la 1.0.0 queda sin confirmar: vende todo lo demás, no alcohol, hasta que el jefe lo
-- revisa en Configuración. Una tienda nueva lo confirma en su configuración inicial.
ALTER TABLE regla_alcohol ADD COLUMN confirmada INTEGER NOT NULL DEFAULT 0 CHECK (confirmada IN (0, 1));
