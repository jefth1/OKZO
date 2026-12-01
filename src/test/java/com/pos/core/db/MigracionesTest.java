package com.pos.core.db;

import static org.junit.jupiter.api.Assertions.assertEquals;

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

        assertEquals(4, entero(bd, "SELECT version FROM version_esquema"));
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

        assertEquals(4, entero(bd, "SELECT version FROM version_esquema"));
        assertEquals(2, entero(bd, "SELECT COUNT(*) FROM usuarios"));
        assertEquals(0, entero(bd, "SELECT SUM(intentos_fallidos) FROM usuarios"));
        assertEquals(2, entero(bd, "SELECT COUNT(*) FROM usuarios WHERE bloqueado_hasta IS NULL"));
        assertEquals(1, entero(bd, "SELECT COUNT(*) FROM sqlite_master WHERE name = 'bitacora'"));
    }
}
