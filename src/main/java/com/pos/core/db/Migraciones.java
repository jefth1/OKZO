package com.pos.core.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import com.pos.core.util.Textos;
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
            "V8__ley_seca_disparadores.sql",
            "V9__tienda_identificador_folios.sql",
            "V10__busqueda_y_alcohol.sql",
            "V11__permisos_usuario.sql",
            "V12__altas_por_aprobar.sql",
            "V13__compras_y_dinero.sql",
            "V14__paquetes_fiado_ticket.sql",
            "V15__logo_ticket.sql",
            "V16__mayoreo_y_comun.sql",
            "V17__desgloses.sql"
    );

    /** Versión que agregó {@code productos.nombre_busqueda}. */
    private static final int VERSION_NOMBRE_BUSQUEDA = 10;

    private Migraciones() {
    }

    /** Última versión de esquema que conoce esta versión de OKZO. */
    public static int versionMasReciente() {
        return SCRIPTS.size();
    }

    private static final java.util.regex.Pattern CREA = java.util.regex.Pattern.compile(
            "CREATE\\s+TABLE\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?\"?(\\w+)", java.util.regex.Pattern.CASE_INSENSITIVE);
    private static final java.util.regex.Pattern BORRA = java.util.regex.Pattern.compile(
            "DROP\\s+TABLE\\s+(?:IF\\s+EXISTS\\s+)?\"?(\\w+)", java.util.regex.Pattern.CASE_INSENSITIVE);
    private static final java.util.regex.Pattern RENOMBRA = java.util.regex.Pattern.compile(
            "ALTER\\s+TABLE\\s+\"?(\\w+)\"?\\s+RENAME\\s+TO\\s+\"?(\\w+)", java.util.regex.Pattern.CASE_INSENSITIVE);

    /**
     * Tablas que existen después de aplicar las migraciones hasta {@code version} (sin {@code version_esquema}): se
     * obtienen de los propios scripts, en orden (crear, borrar, renombrar). Sirve para reconocer una base incompleta.
     */
    public static java.util.Set<String> tablasEsperadas(int version) {
        java.util.Set<String> tablas = new java.util.LinkedHashSet<>();
        for (int i = 0; i < Math.min(version, SCRIPTS.size()); i++) {
            String sql = leerRecurso("/db/migraciones/" + SCRIPTS.get(i));
            for (String sentencia : sql.split(";")) {
                java.util.regex.Matcher m;
                if ((m = CREA.matcher(sentencia)).find()) {
                    tablas.add(m.group(1).toLowerCase());
                } else if ((m = BORRA.matcher(sentencia)).find()) {
                    tablas.remove(m.group(1).toLowerCase());
                } else if ((m = RENOMBRA.matcher(sentencia)).find()) {
                    if (tablas.remove(m.group(1).toLowerCase())) {
                        tablas.add(m.group(2).toLowerCase());
                    }
                }
            }
        }
        return tablas;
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
            if (Math.max(actual, versionObjetivo) >= VERSION_NOMBRE_BUSQUEDA) {
                rellenarNombresDeBusqueda(c);
            }
            return null;
        });
    }

    /**
     * Calcula {@code nombre_busqueda} donde falta: todas las filas al llegar a V10 y, después, las que alguien dé de
     * alta por fuera de la app. Corre en cada arranque; sin filas pendientes es una sola consulta vacía. SQLite no
     * sabe quitar acentos, por eso se calcula aquí con {@link Textos#normalizar}.
     */
    static void rellenarNombresDeBusqueda(Connection c) throws SQLException {
        List<Object[]> pendientes = new java.util.ArrayList<>();
        try (Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("SELECT id, nombre FROM productos WHERE nombre_busqueda IS NULL")) {
            while (rs.next()) {
                pendientes.add(new Object[] {rs.getLong(1), Textos.normalizar(rs.getString(2))});
            }
        }
        if (pendientes.isEmpty()) {
            return;
        }
        try (java.sql.PreparedStatement ps = c.prepareStatement(
                "UPDATE productos SET nombre_busqueda = ? WHERE id = ?")) {
            for (Object[] fila : pendientes) {
                ps.setString(1, (String) fila[1]);
                ps.setLong(2, (Long) fila[0]);
                ps.addBatch();
            }
            ps.executeBatch();
        }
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
