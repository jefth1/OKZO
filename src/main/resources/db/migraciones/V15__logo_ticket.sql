-- ============================================================
-- V15 · 1.2.1: logo arriba de lo que se imprime
-- La imagen va en la base (ya recortada y reducida): viaja con los respaldos y no depende de un archivo de la computadora
-- ============================================================
ALTER TABLE ajustes_ticket ADD COLUMN logo BLOB;
-- Muchos logos ya traen el nombre de la tienda: se puede quitar el que va en letras
ALTER TABLE ajustes_ticket ADD COLUMN con_nombre INTEGER NOT NULL DEFAULT 1 CHECK (con_nombre IN (0, 1));
