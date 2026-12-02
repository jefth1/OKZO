package com.pos.core.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Crea y actualiza el esquema de la base de datos de forma ordenada.
 *
 * <p>Cada cambio de esquema es un script nuevo en {@code /db/migraciones/} que se agrega al
 * final de {@link #SCRIPTS}. Nunca se edita un script ya publicado: así una tienda con datos
 * reales se actualiza sin perder nada al instalar una versión nueva.
 */
public final class Migraciones {

    /** Scripts en orden de aplicación. La posición (1, 2, 3…) es la versión del esquema. */
    private static final List<String> SCRIPTS = List.of(
            "V1__inicial.sql",
            "V2__seguridad.sql",
            "V3__caja.sql",
            "V4__inventario.sql",
            "V5__directorio.sql",
            "V6__reportes.sql",
            "V7__ley_seca_revision.sql",
            "V8__ley_seca_disparadores.sql"
    );

    private Migraciones() {
    }

    /** Aplica, en una sola transacción, los scripts que la base de datos aún no tiene. */
    public static void aplicar(ConexionBD bd) {
        aplicarHasta(bd, SCRIPTS.size());
    }

    /**
     * Aplica los scripts pendientes hasta la versión indicada. Solo las pruebas lo usan con una
     * versión menor (p. ej. para simular una tienda que todavía está en V1 y actualizarla).
     */
    static void aplicarHasta(ConexionBD bd, int versionObjetivo) {
        bd.enTransaccion(c -> {
            try (Statement s = c.createStatement()) {
                s.execute("CREATE TABLE IF NOT EXISTS version_esquema (version INTEGER NOT NULL)");
            }
            int actual = versionActual(c);
            for (int i = actual; i < versionObjetivo; i++) {
                ejecutarScript(c, SCRIPTS.get(i));
            }
            if (actual < versionObjetivo) {
                try (Statement s = c.createStatement()) {
                    s.executeUpdate("DELETE FROM version_esquema");
                    s.executeUpdate("INSERT INTO version_esquema (version) VALUES (" + versionObjetivo + ")");
                }
            }
            return null;
        });
    }

    private static int versionActual(Connection c) throws SQLException {
        try (Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("SELECT MAX(version) FROM version_esquema")) {
            return rs.next() ? rs.getInt(1) : 0; // getInt devuelve 0 si la tabla está vacía
        }
    }

    /** "END;" como palabra completa al final (no "legend;"). */
    private static final java.util.regex.Pattern FIN_TRIGGER =
            java.util.regex.Pattern.compile("\\bEND\\s*;$", java.util.regex.Pattern.CASE_INSENSITIVE);

    private static void ejecutarScript(Connection c, String nombre) throws SQLException {
        String sql = leerRecurso("/db/migraciones/" + nombre);
        try (Statement s = c.createStatement()) {
            // Sentencias separadas por ';'. Un CREATE TRIGGER lleva ';' dentro de su BEGIN … END: sus pedazos
            // se vuelven a juntar hasta llegar a "END;"
            StringBuilder sentencia = new StringBuilder();
            for (String pedazo : sql.split(";")) {
                sentencia.append(pedazo).append(';');
                String texto = sentencia.toString().strip();
                boolean triggerAbierto = texto.toUpperCase().startsWith("CREATE TRIGGER") && !FIN_TRIGGER.matcher(texto).find();
                if (triggerAbierto) {
                    continue;
                }
                if (!pedazo.isBlank()) {
                    s.execute(texto);
                }
                sentencia.setLength(0);
            }
            if (!sentencia.toString().isBlank()) {
                throw new IllegalStateException("El script " + nombre + " tiene un CREATE TRIGGER sin su END;");
            }
        }
    }

    private static String leerRecurso(String ruta) {
        try (InputStream in = Migraciones.class.getResourceAsStream(ruta)) {
            if (in == null) {
                throw new IllegalStateException("No se encontró el script de migración " + ruta);
            }
            // Se quitan los comentarios de línea para que no interfieran al separar por ';'
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(linea -> !linea.strip().startsWith("--"))
                    .collect(Collectors.joining("\n"));
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo leer " + ruta, e);
        }
    }
}
