package com.pos.core.datos;

import com.pos.core.db.Migraciones;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.sqlite.SQLiteConfig;

/**
 * Revisa una base <b>sin escribir nada</b> (conexión de solo lectura, sin activar WAL ni migrar): si existe, si es
 * legible y de OKZO, su versión de esquema y sus marcas de traslado. Se usa al arrancar, antes de abrir la base por la
 * ruta normal.
 */
public final class InspectorBase {

    private InspectorBase() {
    }

    /** Qué tan usable es el archivo. */
    public enum Estado {
        /** No hay archivo. */
        NO_EXISTE,
        /** Está dañado, le faltan tablas o no es una base de OKZO. */
        ILEGIBLE,
        /** Otra conexión la tiene bloqueada (se puede reintentar). */
        BLOQUEADA,
        /** El sistema no deja leerla (permisos): hay que corregir el acceso, no reiniciar la tienda. */
        SIN_ACCESO,
        /** Base de OKZO legible (o archivo vacío, que SQLite trata como base vacía: ver {@link Info#vacia()}). */
        LEGIBLE
    }

    /**
     * Resultado de la revisión.
     *
     * @param version           versión de {@code version_esquema} (0 si no tiene)
     * @param marcada           tiene la tabla {@code traslado} (base vieja ya trasladada o marca de instalación)
     * @param idTraslado        identificador anotado en {@code traslado}, o null
     * @param trasladadaConDatos sus tablas renombradas ({@code _trasladada}) conservan una tienda
     * @param tieneJefe         tiene al menos un jefe registrado (tienda configurada)
     * @param idOrigen          identificador del traslado del que salió esta copia ({@code traslado_origen}), o null
     * @param vacia             no tiene ninguna tabla (archivo de cero bytes o recién creado)
     * @param completa          tiene todas las tablas que corresponden a su versión (una base vieja ya marcada no las
     *                          tiene: están renombradas); quien decide compara primero la versión
     */
    public record Info(Estado estado, int version, boolean marcada, String idTraslado, boolean trasladadaConDatos,
                       boolean tieneJefe, String idOrigen, boolean vacia, boolean completa) {

        static Info de(Estado estado) {
            return new Info(estado, 0, false, null, false, false, null, false, false);
        }

        public boolean legible() {
            return estado == Estado.LEGIBLE;
        }
    }

    /** Revisión de arranque ({@code quick_check}). */
    public static Info inspeccionar(Path archivo) {
        return inspeccionar(archivo, false);
    }

    /** Revisión completa ({@code integrity_check}, también índices y unicidad): antes de publicar una copia. */
    public static Info inspeccionarCompleta(Path archivo) {
        return inspeccionar(archivo, true);
    }

    private static Info inspeccionar(Path archivo, boolean integridadTotal) {
        if (!Files.exists(archivo)) {
            return Info.de(Estado.NO_EXISTE);
        }
        if (!Files.isRegularFile(archivo)) {
            return Info.de(Estado.ILEGIBLE);
        }
        if (!Files.isReadable(archivo)) {
            return Info.de(Estado.SIN_ACCESO);
        }
        SQLiteConfig config = new SQLiteConfig();
        config.setReadOnly(true);
        config.setBusyTimeout(2000);
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + archivo.toAbsolutePath(), config.toProperties());
             Statement s = c.createStatement()) {
            try (ResultSet rs = s.executeQuery(integridadTotal ? "PRAGMA integrity_check" : "PRAGMA quick_check")) {
                if (!rs.next() || !"ok".equalsIgnoreCase(rs.getString(1))) {
                    return Info.de(Estado.ILEGIBLE);
                }
            }
            boolean vacia = contar(s, "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table'") == 0;
            boolean conVersion = existeTabla(s, "version_esquema");
            if (!vacia && !conVersion) {
                return Info.de(Estado.ILEGIBLE); // tiene tablas pero no es de OKZO
            }
            int version = conVersion ? (int) contar(s, "SELECT COALESCE(MAX(version), 0) FROM version_esquema") : 0;
            if (version > Migraciones.versionMasReciente()) {
                // Versión más nueva: no se consulta nada de un esquema que esta OKZO no conoce (quien decide avisa)
                return new Info(Estado.LEGIBLE, version, false, null, false, false, null, vacia, false);
            }
            boolean marcada = existeTabla(s, "traslado");
            try {
                // Debe tener todas las tablas de su versión (si faltan: truncada, ajena o una base vieja ya trasladada,
                // cuyas tablas están renombradas). La marca es evidencia de traslado, no exime de esto.
                boolean completa = faltantes(s, version).isEmpty();
                String idTraslado = marcada ? texto(s, "SELECT id FROM traslado LIMIT 1") : null;
                boolean trasladadaConDatos = existeTabla(s, "tienda_trasladada")
                        && contar(s, "SELECT COUNT(*) FROM tienda_trasladada") > 0;
                boolean tieneJefe = existeTabla(s, "usuarios")
                        && contar(s, "SELECT COUNT(*) FROM usuarios WHERE rol = 'ADMINISTRADOR'") > 0;
                String idOrigen = existeTabla(s, "traslado_origen")
                        ? texto(s, "SELECT id FROM traslado_origen LIMIT 1") : null;
                return new Info(Estado.LEGIBLE, version, marcada, idTraslado, trasladadaConDatos, tieneJefe, idOrigen,
                        vacia, completa);
            } catch (SQLException e) {
                if (clasificar(e) != Estado.ILEGIBLE) {
                    throw e;
                }
                // Una columna o tabla esperada no está: legible, con su versión, pero incompleta
                return new Info(Estado.LEGIBLE, version, marcada, null, false, false, null, vacia, false);
            }
        } catch (SQLException e) {
            return Info.de(clasificar(e));
        }
    }

    /** Bloqueo y falta de acceso se distinguen de una base dañada: tienen otro remedio. */
    private static Estado clasificar(SQLException e) {
        int codigo = e.getErrorCode() & 0xFF; // código primario de SQLite (sin el extendido)
        String texto = String.valueOf(e.getMessage()).toLowerCase();
        if (codigo == 5 || codigo == 6 || texto.contains("database is locked") || texto.contains("busy")) {
            return Estado.BLOQUEADA; // SQLITE_BUSY, SQLITE_LOCKED
        }
        if (codigo == 3 || codigo == 14 || texto.contains("unable to open") || texto.contains("permission")) {
            return Estado.SIN_ACCESO; // SQLITE_PERM, SQLITE_CANTOPEN
        }
        return Estado.ILEGIBLE; // "file is not a database", SQLITE_CORRUPT…
    }

    /** Tablas que las migraciones hasta esa versión crean y que la base no tiene. */
    private static List<String> faltantes(Statement s, int version) throws SQLException {
        List<String> faltan = new ArrayList<>();
        for (String tabla : Migraciones.tablasEsperadas(version)) {
            if (!existeTabla(s, tabla)) {
                faltan.add(tabla);
            }
        }
        return faltan;
    }

    static boolean existeTabla(Statement s, String nombre) throws SQLException {
        try (PreparedStatement ps = s.getConnection().prepareStatement(
                "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = ?")) {
            ps.setString(1, nombre);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getLong(1) > 0;
            }
        }
    }

    private static long contar(Statement s, String sql) throws SQLException {
        try (ResultSet rs = s.executeQuery(sql)) {
            return rs.next() ? rs.getLong(1) : 0;
        }
    }

    private static String texto(Statement s, String sql) throws SQLException {
        try (ResultSet rs = s.executeQuery(sql)) {
            return rs.next() ? rs.getString(1) : null;
        }
    }
}
