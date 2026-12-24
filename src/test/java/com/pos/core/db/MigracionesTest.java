package com.pos.core.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Path;
import java.sql.ResultSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MigracionesTest {

    @TempDir
    Path carpeta;

    private static int entero(ConexionBD bd, String sql) {
        return bd.usar(c -> {
            try (ResultSet rs = c.createStatement().executeQuery(sql)) {
                rs.next();
                return rs.getInt(1);
            }
        });
    }

    @Test
    void aplicarDosVecesNoRepiteNadaYRegistraLaVersion() {
        ConexionBD bd = new ConexionBD(carpeta.resolve("m.db"));
        Migraciones.aplicar(bd);
        Migraciones.aplicar(bd); // segunda vez: no debe fallar (p. ej. "tabla ya existe")

        assertEquals(Migraciones.versionMasReciente(), entero(bd, "SELECT version FROM version_esquema"));
        assertEquals(1, entero(bd, "SELECT COUNT(*) FROM version_esquema"));
    }

    @Test
    void unaTiendaEnV1SeActualizaALaUltimaVersionSinPerderSusUsuarios() {
        // Caso real: la tienda ya se configuró con la versión del Módulo 1 (esquema V1)
        ConexionBD bd = new ConexionBD(carpeta.resolve("v1.db"));
        Migraciones.aplicarHasta(bd, 1);
        bd.usar(c -> c.createStatement().executeUpdate(
                "INSERT INTO usuarios (nombre, rol, hash_secreto) VALUES ('Emiliano', 'ADMINISTRADOR', 'x'),"
                        + " ('Gonzalo', 'TRABAJADOR', 'y')"));

        Migraciones.aplicar(bd);

        assertEquals(Migraciones.versionMasReciente(), entero(bd, "SELECT version FROM version_esquema"));
        assertEquals(2, entero(bd, "SELECT COUNT(*) FROM usuarios"));
        assertEquals(0, entero(bd, "SELECT SUM(intentos_fallidos) FROM usuarios"));
        assertEquals(2, entero(bd, "SELECT COUNT(*) FROM usuarios WHERE bloqueado_hasta IS NULL"));
        assertEquals(1, entero(bd, "SELECT COUNT(*) FROM sqlite_master WHERE name = 'bitacora'"));
    }

    @Test
    void unaBaseEnV3ConMovimientosPasaAV4SinPerderNada() {
        // Quien ya probó Caja (esquema V3) conserva productos y movimientos; los nuevos campos quedan vacíos
        ConexionBD bd = new ConexionBD(carpeta.resolve("v3.db"));
        Migraciones.aplicarHasta(bd, 3);
        bd.usar(c -> {
            var s = c.createStatement();
            s.executeUpdate("INSERT INTO usuarios (nombre, rol, hash_secreto) VALUES ('Emiliano', 'ADMINISTRADOR', 'x')");
            s.executeUpdate("INSERT INTO productos (codigo_barras, nombre, unidad, precio_centavos, existencia) "
                    + "VALUES ('7501', 'Leche', 'PIEZA', 2950, 12000)");
            s.executeUpdate("INSERT INTO movimientos_inventario (producto_id, tipo, cantidad, referencia, usuario_id, fecha) "
                    + "VALUES (1, 'ENTRADA', 12000, 'Inventario inicial', 1, '2026-11-30 08:00:00')");
            return null;
        });

        Migraciones.aplicar(bd);

        assertEquals(Migraciones.versionMasReciente(), entero(bd, "SELECT version FROM version_esquema"));
        assertEquals(12000, entero(bd, "SELECT existencia FROM productos WHERE codigo_barras = '7501'"));
        assertEquals(1, entero(bd, "SELECT COUNT(*) FROM movimientos_inventario "
                + "WHERE costo_unitario_centavos IS NULL AND proveedor_id IS NULL"));
        assertEquals(1, entero(bd, "SELECT COUNT(*) FROM sqlite_master WHERE name = 'idx_movimientos_fecha'"));
    }

    @Test
    void unaTiendaQueActualizaDeV9RecibeLosNombresDeBusquedaYElHorarioSinConfirmar() {
        ConexionBD bd = new ConexionBD(carpeta.resolve("v9.db"));
        Migraciones.aplicarHasta(bd, 9);
        bd.usar(c -> c.createStatement().executeUpdate("INSERT INTO productos (codigo_barras, nombre, unidad, "
                + "precio_centavos) VALUES ('1', 'Piña en almíbar', 'PIEZA', 4000)"));
        Migraciones.aplicar(bd);
        assertEquals(1, entero(bd, "SELECT COUNT(*) FROM productos WHERE nombre_busqueda = 'pina en almibar'"));
        assertEquals(1, new com.pos.core.dao.ProductoDAOSQLite(bd).buscarPorTexto("PIÑA", 30).size());
        assertEquals(0, entero(bd, "SELECT confirmada FROM regla_alcohol"), "El jefe debe confirmar el horario");
    }

    @Test
    void unaTiendaQueActualizaDeV10DaLosPermisosPorOmisionASusCajeros() {
        ConexionBD bd = new ConexionBD(carpeta.resolve("v10.db"));
        Migraciones.aplicarHasta(bd, 10);
        bd.usar(c -> c.createStatement().executeUpdate("INSERT INTO usuarios (nombre, rol, hash_secreto) VALUES "
                + "('Don Beto', 'ADMINISTRADOR', 'x'), ('Ana', 'TRABAJADOR', 'y'), ('Luis', 'TRABAJADOR', 'z')"));
        new com.pos.core.dao.TiendaDAOSQLite(bd).guardarNombre("Abarrotes Mary");
        Migraciones.aplicar(bd);
        assertEquals(1, entero(bd, "SELECT revisar_permisos FROM tienda"), "Inicio avisa al jefe que los revise");
        com.pos.core.dao.PermisoDAOSQLite permisos = new com.pos.core.dao.PermisoDAOSQLite(bd);
        java.util.Map<Integer, java.util.Set<com.pos.core.model.Permiso>> todos = permisos.deTodos();
        assertEquals(2, todos.size(), "Solo los cajeros: el jefe lo puede todo sin filas");
        todos.values().forEach(s -> assertEquals(com.pos.core.model.Permiso.porOmision(), s));
        // Un permiso de una versión más nueva no impide leer los demás
        bd.usar(c -> c.createStatement().executeUpdate("INSERT INTO permisos_usuario SELECT id, 'DEL_FUTURO' "
                + "FROM usuarios WHERE nombre = 'Ana'"));
        int ana = entero(bd, "SELECT id FROM usuarios WHERE nombre = 'Ana'");
        assertEquals(com.pos.core.model.Permiso.porOmision(), permisos.de(ana));
    }

    @Test
    void unaBaseQueYaTeniaV7RecibeLosDisparadoresDeLeySeca() {
        ConexionBD bd = new ConexionBD(carpeta.resolve("v7.db"));
        Migraciones.aplicarHasta(bd, 7);
        bd.usar(c -> c.createStatement().executeUpdate(
                "INSERT INTO dias_ley_seca (fecha, motivo, revision) VALUES ('2026-12-20', 'Elecciones', 'vieja')"));
        Migraciones.aplicar(bd);
        assertEquals(2, entero(bd, "SELECT COUNT(*) FROM sqlite_master WHERE type = 'trigger' AND name LIKE 'ley_seca_revision_%'"));
        // Como una copia vieja de la app: cambia el motivo sin tocar la revisión; la base la renueva
        bd.usar(c -> c.createStatement().executeUpdate("UPDATE dias_ley_seca SET motivo = 'Otro' WHERE fecha = '2026-12-20'"));
        assertEquals(0, entero(bd, "SELECT COUNT(*) FROM dias_ley_seca WHERE revision = 'vieja'"));
    }

    @Test
    void unaBaseConLaV7IntermediaQueYaTraiaLosDisparadoresTambienPasaAV8() {
        ConexionBD bd = new ConexionBD(carpeta.resolve("v7b.db"));
        Migraciones.aplicarHasta(bd, 7);
        bd.usar(c -> {
            var s = c.createStatement();
            s.execute("CREATE TRIGGER ley_seca_revision_alta AFTER INSERT ON dias_ley_seca BEGIN "
                    + "UPDATE dias_ley_seca SET revision = lower(hex(randomblob(8))) WHERE fecha = NEW.fecha; END");
            s.execute("CREATE TRIGGER ley_seca_revision_edicion AFTER UPDATE OF motivo ON dias_ley_seca BEGIN "
                    + "UPDATE dias_ley_seca SET revision = lower(hex(randomblob(8))) WHERE fecha = NEW.fecha; END");
            return null;
        });
        Migraciones.aplicar(bd);
        assertEquals(Migraciones.versionMasReciente(), entero(bd, "SELECT version FROM version_esquema"));
        assertEquals(2, entero(bd, "SELECT COUNT(*) FROM sqlite_master WHERE type = 'trigger' AND name LIKE 'ley_seca_revision_%'"));
    }

    @Test
    void laV9DaUnIdentificadorALaTiendaExistenteYALaNueva() {
        ConexionBD existente = new ConexionBD(carpeta.resolve("v8.db"));
        Migraciones.aplicarHasta(existente, 8);
        existente.usar(c -> c.createStatement().executeUpdate("INSERT INTO tienda (id, nombre) VALUES (1, 'La Esquina')"));
        Migraciones.aplicar(existente);
        assertEquals(32, entero(existente, "SELECT length(identificador) FROM tienda"));
        assertEquals(1, entero(existente, "SELECT folio_minimo FROM tienda"));

        ConexionBD nueva = new ConexionBD(carpeta.resolve("nueva.db"));
        Migraciones.aplicar(nueva);
        nueva.usar(c -> c.createStatement().executeUpdate("INSERT INTO tienda (id, nombre) VALUES (1, 'Nueva')"));
        assertEquals(32, entero(nueva, "SELECT length(identificador) FROM tienda"));
    }

    @Test
    void unaTiendaEn120ConservaSuTicketYEmpiezaSinLogo() {
        ConexionBD bd = new ConexionBD(carpeta.resolve("v14.db"));
        Migraciones.aplicarHasta(bd, 14);
        bd.usar(c -> c.createStatement().executeUpdate("UPDATE ajustes_ticket SET impresora = 'EPSON', papel = 'MM58', "
                + "encabezado = 'Tel. 833'"));
        Migraciones.aplicar(bd);
        assertEquals(new com.pos.core.model.AjustesTicket("EPSON", com.pos.core.model.AjustesTicket.Papel.MM58, true, false,
                false, null, true, "Tel. 833", "¡Gracias por su compra!"), new com.pos.core.dao.TiendaDAOSQLite(bd).ajustesTicket());
    }

    @Test
    void unaTiendaEn110ConservaSusPagosYPuedeFiar() {
        ConexionBD bd = new ConexionBD(carpeta.resolve("v13.db"));
        Migraciones.aplicarHasta(bd, 13);
        bd.usar(c -> {
            var s = c.createStatement();
            s.executeUpdate("INSERT INTO usuarios (nombre, rol, hash_secreto) VALUES ('Ana', 'TRABAJADOR', 'y')");
            s.executeUpdate("INSERT INTO turnos (abierto_por, fondo_centavos, abierto_en) VALUES (1, 0, '2026-12-20 08:00:00')");
            s.executeUpdate("INSERT INTO productos (codigo_barras, nombre, unidad, precio_centavos, existencia) "
                    + "VALUES ('7501', 'Leche', 'PIEZA', 2950, 22000)");
            s.executeUpdate("INSERT INTO ventas (folio, turno_id, usuario_id, estado, creada_en, cobrada_en, total_centavos, "
                    + "cambio_centavos) VALUES (1, 1, 1, 'COBRADA', '2026-12-20 09:00:00', '2026-12-20 09:00:00', 2950, 50)");
            s.executeUpdate("INSERT INTO venta_lineas (venta_id, renglon, producto_id, nombre, unidad, es_alcohol, cantidad, "
                    + "precio_unitario_centavos, importe_centavos) VALUES (1, 0, 1, 'Leche', 'PIEZA', 0, 1000, 2950, 2950)");
            s.executeUpdate("INSERT INTO pagos (venta_id, metodo, monto_centavos, referencia) VALUES "
                    + "(1, 'TARJETA', 1000, '1234'), (1, 'EFECTIVO', 2000, '')");
            return null;
        });
        new com.pos.core.dao.TiendaDAOSQLite(bd).guardarNombre("Abarrotes Mary");
        Migraciones.aplicar(bd);
        var venta = new com.pos.core.dao.VentaDAOSQLite(bd).buscarPorFolio(1).orElseThrow();
        assertEquals(java.util.List.of(new com.pos.core.model.Caja.Pago(com.pos.core.model.Caja.MetodoPago.TARJETA, 1000, "1234"),
                new com.pos.core.model.Caja.Pago(com.pos.core.model.Caja.MetodoPago.EFECTIVO, 2000, "")), venta.pagos());
        assertEquals("Ana", venta.cajero());
        assertEquals(1, venta.lineas().get(0).piezas());
        assertEquals(1, entero(bd, "SELECT COUNT(*) FROM permisos_usuario WHERE permiso = 'FIADO'"));
        assertEquals(1, entero(bd, "SELECT COUNT(*) FROM sqlite_master WHERE name = 'idx_pagos_venta'"));
        bd.usar(c -> c.createStatement().executeUpdate(
                "INSERT INTO pagos (venta_id, metodo, monto_centavos) VALUES (1, 'FIADO', 100)"));
        assertFalse(new com.pos.core.dao.TiendaDAOSQLite(bd).ajustesTicket().hayImpresora(), "Sigue sin imprimir hasta que lo elija");
        assertEquals(0, entero(bd, "SELECT COUNT(*) FROM pragma_foreign_key_check"));
    }

    @Test
    void unaTiendaEn101ConservaSusEntradasComoCompras() {
        ConexionBD bd = new ConexionBD(carpeta.resolve("v12.db"));
        Migraciones.aplicarHasta(bd, 12);
        bd.usar(c -> {
            var s = c.createStatement();
            s.executeUpdate("INSERT INTO usuarios (nombre, rol, hash_secreto) VALUES ('Beto', 'ADMINISTRADOR', 'x'), "
                    + "('Ana', 'TRABAJADOR', 'y')");
            s.executeUpdate("INSERT INTO proveedores (nombre) VALUES ('Lala')");
            s.executeUpdate("INSERT INTO productos (codigo_barras, nombre, unidad, precio_centavos, existencia) "
                    + "VALUES ('7501', 'Leche', 'PIEZA', 2950, 22000)");
            s.executeUpdate("INSERT INTO movimientos_inventario (producto_id, tipo, cantidad, referencia, usuario_id, fecha, "
                    + "costo_unitario_centavos, proveedor_id) VALUES "
                    + "(1, 'ENTRADA', 10000, 'Alta del producto', 1, '2026-11-01 08:00:00', 2000, 1), "
                    + "(1, 'ENTRADA', 12000, 'Entrada: factura 3', 1, '2026-11-20 08:00:00', 2100, 1)");
            return null;
        });
        new com.pos.core.dao.TiendaDAOSQLite(bd).guardarNombre("Abarrotes Mary");
        Migraciones.aplicar(bd);
        assertEquals(25_200, entero(bd, "SELECT SUM(importe_compra_centavos) FROM movimientos_inventario"));
        assertEquals(0, entero(bd, "SELECT dias_visita FROM proveedores"));
        assertEquals(1, entero(bd, "SELECT COUNT(*) FROM permisos_usuario WHERE permiso = 'MOVER_DINERO'"));
        assertEquals(1, entero(bd, "SELECT revisar_permisos FROM tienda"));
    }
}
