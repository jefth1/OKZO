-- =============================================================
-- V11 · 1.0.1 · G3: permisos del cajero que elige el jefe
-- =============================================================

-- Una fila por permiso concedido a un cajero (el jefe los tiene todos y no tiene filas).
-- Sin CHECK sobre el nombre del permiso: una versión futura puede agregar permisos sin reconstruir la tabla, y el DAO
-- ignora los que no conoce.
CREATE TABLE permisos_usuario (
    usuario_id INTEGER NOT NULL REFERENCES usuarios (id) ON DELETE CASCADE,
    permiso    TEXT    NOT NULL,
    PRIMARY KEY (usuario_id, permiso)
) WITHOUT ROWID;

-- Los cajeros que ya existían reciben los permisos por omisión (ver productos e inventario, registrar entradas y
-- proveedores), igual que un cajero nuevo
INSERT INTO permisos_usuario (usuario_id, permiso)
SELECT u.id, p.permiso
FROM usuarios u,
     (SELECT 'VER_INVENTARIO' AS permiso UNION ALL SELECT 'REGISTRAR_ENTRADAS' UNION ALL SELECT 'PROVEEDORES') p
WHERE u.rol = 'TRABAJADOR';

-- Una tienda que actualiza con cajeros ya registrados: Inicio le avisa al jefe que ahora pueden cuidar los productos
-- (con los permisos por omisión) hasta que los revise. Una tienda nueva no lo necesita.
ALTER TABLE tienda ADD COLUMN revisar_permisos INTEGER NOT NULL DEFAULT 0 CHECK (revisar_permisos IN (0, 1));
UPDATE tienda SET revisar_permisos = 1 WHERE EXISTS (SELECT 1 FROM usuarios WHERE rol = 'TRABAJADOR');
