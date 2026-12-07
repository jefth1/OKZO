package com.pos.core.datos;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import org.sqlite.SQLiteConfig;

/**
 * Traslada la base de la 1.0.0 ({@code ~/.okzo/okzo.db}) a {@code ~/.okzo/datos/okzo.db}, fuera del alcance de una
 * copia vieja de OKZO, y deja marcada la ruta vieja para que esa copia falle en lugar de crear una tienda aparte.
 *
 * <p>El traslado nunca suelta la base vieja: desde que comprueba que está libre hasta que la marca, SQLite retiene su
 * bloqueo exclusivo. Cada paso que debe sobrevivir a un apagón se sincroniza con el disco antes del siguiente. Ver
 * «Versión 1.0.1 · G1.1» en {@code contexto/05-modulos.md}.
 */
public final class Traslado {

    /** Última versión de esquema de la 1.0.0: con ella, una 1.0.0 no aplica migraciones sobre la marca. */
    public static final int VERSION_1_0_0 = 8;
    static final String SUFIJO = "_trasladada";
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private final CarpetaDatos carpeta;
    private final Clock reloj;

    public Traslado(CarpetaDatos carpeta, Clock reloj) {
        this.carpeta = carpeta;
        this.reloj = reloj;
    }

    /** La base vieja la tiene abierta otra ventana de OKZO: no se puede trasladar ahora. */
    public static final class OcupadaException extends Exception {
        OcupadaException() {
            super("La base de datos está abierta en otra ventana de OKZO.");
        }
    }

    /**
     * Traslado completo (pasos 1–5 del plan). Requiere que no exista la base vigente.
     *
     * @throws OcupadaException si otra ventana tiene abierta la base vieja (no se tocó nada)
     */
    public void trasladar() throws OcupadaException, IOException, SQLException {
        Path vieja = carpeta.vieja();
        Path vigente = carpeta.vigente();
        if (Files.exists(vigente)) {
            throw new IllegalStateException("Ya existe la base vigente: no se traslada encima");
        }
        boolean creoDatos = !Files.isDirectory(carpeta.datos());
        CarpetaDatos.crearPrivada(carpeta.datos());
        if (creoDatos) {
            CarpetaDatos.sincronizarCarpeta(carpeta.raiz());
        }
        try (Connection c = abrirExclusiva(vieja)) {
            // El temporal de un intento anterior se aparta (y queda en disco) antes de cambiar el identificador:
            // así un apagón aquí no deja una copia legítima con un identificador que ya no cuadra
            Path temporal = carpeta.temporalTraslado();
            if (Files.exists(temporal)) {
                apartar(temporal, "okzo-traslado-incompleto");
            }
            // Paso 3: «en curso» con un identificador que también llevará la copia
            String id = UUID.randomUUID().toString();
            escribirSincronizado(carpeta.enCurso(), id);
            CarpetaDatos.sincronizarCarpeta(carpeta.datos());

            try (PreparedStatement ps = c.prepareStatement("VACUUM INTO ?")) {
                ps.setString(1, temporal.toString());
                ps.execute();
            }
            CarpetaDatos.privado(temporal);
            grabarOrigen(temporal, id);
            if (!esCopiaValida(temporal, id)) {
                Files.deleteIfExists(temporal); // la copia que se acaba de hacer, de la vieja que sigue intacta
                throw new IOException("La copia de la base no pasó la verificación");
            }
            CarpetaDatos.sincronizarArchivo(temporal);
            publicarSinReemplazar(temporal, vigente);
            CarpetaDatos.sincronizarCarpeta(carpeta.datos());

            // Paso 4: en una sola transacción, la marca y el renombrado
            marcar(c, id, vigente.toString());
        }
        // Paso 5: la base vieja ya está cerrada (bloqueo suelto)
        terminar();
    }

    /** Paso 5 (también para un traslado que se interrumpió justo después de la marca). */
    public void terminar() throws IOException {
        Files.deleteIfExists(carpeta.enCurso());
        CarpetaDatos.sincronizarCarpeta(carpeta.datos());
        marcarInstalada();
    }

    /** Escribe el rastro de que la 1.0.1 terminó su primer arranque. */
    public void marcarInstalada() throws IOException {
        if (!Files.exists(carpeta.instalada())) {
            escribirSincronizado(carpeta.instalada(), LocalDateTime.now(reloj).toString());
            CarpetaDatos.sincronizarCarpeta(carpeta.raiz());
        }
    }

    /**
     * Marca de instalación nueva en la ruta vieja: en una sola transacción, {@code traslado} y {@code version_esquema}
     * en 8, sin tablas de operación. Una 1.0.0 no migra nada sobre ella y falla antes del asistente inicial.
     */
    public void crearMarcaNueva() throws IOException, SQLException {
        Path vieja = carpeta.vieja();
        crearArchivoPrivado(vieja);
        try (Connection c = DriverManager.getConnection(url(vieja), configuracion(SQLiteConfig.TransactionMode.IMMEDIATE)
                .toProperties()); Statement s = c.createStatement()) {
            s.execute("BEGIN IMMEDIATE");
            try {
                s.execute("CREATE TABLE IF NOT EXISTS version_esquema (version INTEGER NOT NULL)");
                s.execute("DELETE FROM version_esquema");
                s.execute("INSERT INTO version_esquema (version) VALUES (" + VERSION_1_0_0 + ")");
                crearTablaTraslado(c, "instalacion-nueva", carpeta.vigente().toString());
                s.execute("COMMIT");
            } catch (SQLException e) {
                s.execute("ROLLBACK");
                throw e;
            }
        }
        CarpetaDatos.sincronizarCarpeta(carpeta.raiz());
    }

    /**
     * Marca una base sin marca que <b>no tiene jefe</b> (la creó una copia vieja de OKZO después de la 1.0.1): renombra
     * sus tablas como en el paso 4, sin copiarla. Ya con el bloqueo exclusivo se vuelve a comprobar que siga sin jefe
     * y que su esquema sea de la 1.0.0 (la copia vieja pudo terminar de configurarse entre la revisión y el bloqueo).
     *
     * @return true si se marcó; false si ya tiene jefe o un esquema que no es de la 1.0.0 (no se tocó)
     * @throws OcupadaException si otra ventana la tiene abierta (se reintenta en el siguiente arranque)
     */
    public boolean marcarSinCopia() throws OcupadaException, SQLException {
        try (Connection c = abrirExclusiva(carpeta.vieja()); Statement s = c.createStatement()) {
            if (InspectorBase.existeTabla(s, "version_esquema")) {
                try (ResultSet rs = s.executeQuery("SELECT COALESCE(MAX(version), 0) FROM version_esquema")) {
                    if (rs.next() && rs.getInt(1) > VERSION_1_0_0) {
                        return false;
                    }
                }
            }
            if (InspectorBase.existeTabla(s, "usuarios")) {
                try (ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM usuarios WHERE rol = 'ADMINISTRADOR'")) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        return false;
                    }
                }
            }
            marcar(c, "sin-jefe", carpeta.vigente().toString());
            return true;
        }
    }

    /**
     * Deshace la marca de un traslado incompleto (marca puesta pero sin base vigente): devuelve sus nombres a las
     * tablas y quita {@code traslado}, en una sola transacción. Después se repite el traslado.
     */
    public void deshacerMarca() throws OcupadaException, SQLException {
        try (Connection c = abrirExclusiva(carpeta.vieja()); Statement s = c.createStatement()) {
            s.execute("BEGIN IMMEDIATE");
            try {
                for (String tabla : tablas(c, true)) {
                    s.execute("ALTER TABLE \"" + tabla + "\" RENAME TO \""
                            + tabla.substring(0, tabla.length() - SUFIJO.length()) + "\"");
                }
                s.execute("DROP TABLE traslado");
                s.execute("COMMIT");
            } catch (SQLException e) {
                s.execute("ROLLBACK");
                throw e;
            }
        }
    }

    /**
     * Aparta un archivo (con su {@code -wal}) en una carpeta propia junto a él ({@code <prefijo>-<fecha>/}), creada en
     * exclusiva para este intento: nada de lo que hay dentro puede ser ajeno. Nunca se borra una base sin que exista
     * antes su copia completa: primero se <b>copian</b> base y WAL a esa carpeta y se sincronizan, y solo después se
     * borra el original (SHM, WAL, base). El registro {@code apartado-en-curso} dice la fase y qué archivos (y de qué
     * tamaño) forman la copia; si se interrumpe, {@link #completarApartado} lo resuelve sin separar una base de su WAL.
     *
     * @return la carpeta con la copia
     */
    public Path apartar(Path archivo, String prefijo) throws IOException {
        String fecha = LocalDateTime.now(reloj).format(FECHA);
        Path destino = archivo.resolveSibling(prefijo + "-" + fecha);
        for (int i = 2; ; i++) {
            try {
                Files.createDirectory(destino); // exclusiva: falla si ya existe
                break;
            } catch (FileAlreadyExistsException e) {
                destino = archivo.resolveSibling(prefijo + "-" + fecha + "-" + i);
            }
        }
        CarpetaDatos.privada(destino);
        CarpetaDatos.sincronizarCarpeta(archivo.getParent());
        long tamanoBase = Files.size(archivo);
        Path wal = conExtra(archivo, "-wal");
        long tamanoWal = Files.exists(wal) ? Files.size(wal) : -1;
        Path registro = archivo.resolveSibling(APARTADO_EN_CURSO);
        anotarFase(registro, archivo, destino, FASE_COPIANDO, tamanoBase, tamanoWal);
        copiar(archivo, destino.resolve(archivo.getFileName()));
        if (tamanoWal >= 0) {
            copiar(wal, destino.resolve(wal.getFileName()));
        }
        CarpetaDatos.sincronizarCarpeta(destino);
        anotarFase(registro, archivo, destino, FASE_BORRANDO, tamanoBase, tamanoWal);
        borrarOriginal(archivo);
        retirarRegistro(registro);
        return destino;
    }

    /**
     * Resuelve un apartado interrumpido en la carpeta indicada. Copiando: el original sigue intacto; se vacía y quita la
     * carpeta del intento (es de OKZO: se creó en exclusiva). Borrando: solo si la copia tiene todos sus archivos con
     * el tamaño anotado se termina de borrar el original; si no, se detiene sin borrar. Sin registro no hace nada; con
     * un registro ilegible no toca nada.
     */
    public static void completarApartado(Path carpetaArchivos) throws IOException {
        Path registro = carpetaArchivos.resolve(APARTADO_EN_CURSO);
        if (!Files.exists(registro)) {
            return;
        }
        String[] partes = Files.readString(registro, StandardCharsets.UTF_8).split("\n");
        // Todo se valida antes de tocar un archivo: nombres simples, destino con la forma de una carpeta de apartado
        // (nunca la carpeta de datos ni el propio original), tamaño de base no negativo y WAL ≥ −1 (−1 = no había)
        if (partes.length != 5 || !nombreSimple(partes[0]) || !nombreSimple(partes[1])
                || !DESTINO_APARTADO.matcher(partes[1].strip()).matches()
                || partes[0].strip().equals(partes[1].strip())) {
            throw new IOException("Registro de apartado ilegible: " + registro);
        }
        Path archivo = carpetaArchivos.resolve(partes[0].strip());
        Path destino = carpetaArchivos.resolve(partes[1].strip());
        long tamanoBase;
        long tamanoWal;
        try {
            tamanoBase = Long.parseLong(partes[3].strip());
            tamanoWal = Long.parseLong(partes[4].strip());
        } catch (NumberFormatException e) {
            throw new IOException("Registro de apartado ilegible: " + registro, e);
        }
        if (tamanoBase < 0 || tamanoWal < -1) {
            throw new IOException("Registro de apartado ilegible: " + registro);
        }
        boolean hayCarpeta = Files.exists(destino, LinkOption.NOFOLLOW_LINKS);
        if (hayCarpeta && !esCarpetaPropia(carpetaArchivos, destino)) {
            // Un enlace, una unión de NTFS o un archivo con ese nombre no es la carpeta que creó OKZO: no se toca nada
            throw new IOException("El destino del apartado no es una carpeta propia: " + destino);
        }
        Path copiaBase = destino.resolve(archivo.getFileName());
        Path copiaWal = destino.resolve(archivo.getFileName() + "-wal");
        switch (partes[2].strip()) {
            case FASE_COPIANDO -> {
                if (!hayCarpeta) {
                    break; // se cortó antes de crearla del todo: el original está intacto y no hay nada que quitar
                }
                Files.deleteIfExists(copiaBase);
                Files.deleteIfExists(copiaWal);
                Files.deleteIfExists(destino); // solo si quedó vacía: si tiene algo más, falla y no se toca
            }
            case FASE_BORRANDO -> {
                boolean copiaCompleta = hayCarpeta && tamano(copiaBase) == tamanoBase
                        && (tamanoWal < 0 ? !Files.exists(copiaWal, LinkOption.NOFOLLOW_LINKS)
                                          : tamano(copiaWal) == tamanoWal);
                if (!copiaCompleta) {
                    throw new IOException("La copia apartada en " + destino + " está incompleta: no se borra el original");
                }
                borrarOriginal(archivo);
            }
            default -> throw new IOException("Registro de apartado ilegible: " + registro);
        }
        retirarRegistro(registro);
    }

    static final String APARTADO_EN_CURSO = "apartado-en-curso";
    /** Forma del nombre de una carpeta de apartado: {@code okzo-<prefijo>-<fecha>[-n]}. */
    private static final Pattern DESTINO_APARTADO =
            Pattern.compile("okzo-[a-z]+(-[a-z]+)*-\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2}(-\\d+)?");
    private static final String FASE_COPIANDO = "copiando";
    private static final String FASE_BORRANDO = "borrando";

    private static Path conExtra(Path base, String extra) {
        return base.resolveSibling(base.getFileName() + extra);
    }

    /**
     * Una carpeta real dentro de {@code carpeta}: sin seguir enlaces es un directorio (no «otro», como una unión de
     * NTFS que Java puede ver como directorio) y su ruta real es exactamente {@code carpeta/<nombre>}, así que ningún
     * enlace ni unión la desvía a otro lugar.
     */
    private static boolean esCarpetaPropia(Path carpeta, Path destino) throws IOException {
        BasicFileAttributes atributos =
                Files.readAttributes(destino, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (!atributos.isDirectory() || atributos.isOther() || atributos.isSymbolicLink()) {
            return false;
        }
        return destino.toRealPath().equals(carpeta.toRealPath().resolve(destino.getFileName().toString()));
    }

    /** Tamaño de un archivo regular (sin seguir enlaces); −1 si no existe o no es un archivo regular. */
    private static long tamano(Path archivo) throws IOException {
        return Files.isRegularFile(archivo, LinkOption.NOFOLLOW_LINKS) ? Files.size(archivo) : -1;
    }

    /** Copia sin reemplazar, privada y sincronizada. */
    private static void copiar(Path origen, Path copia) throws IOException {
        Files.copy(origen, copia);
        CarpetaDatos.privado(copia);
        CarpetaDatos.sincronizarArchivo(copia);
    }

    /** Borra el original: SHM y WAL primero, la base al final (su copia completa ya está en disco). */
    private static void borrarOriginal(Path archivo) throws IOException {
        Files.deleteIfExists(conExtra(archivo, "-shm"));
        Files.deleteIfExists(conExtra(archivo, "-wal"));
        Files.deleteIfExists(archivo);
    }

    /** Escribe el registro de forma atómica (temporal + reemplazo), para que nunca quede a medio escribir. */
    private static void anotarFase(Path registro, Path archivo, Path destino, String fase, long tamanoBase,
                                   long tamanoWal) throws IOException {
        Path temporal = registro.resolveSibling(APARTADO_EN_CURSO + ".tmp");
        escribirSincronizado(temporal, archivo.getFileName() + "\n" + destino.getFileName() + "\n" + fase + "\n"
                + tamanoBase + "\n" + tamanoWal);
        Files.move(temporal, registro, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        CarpetaDatos.sincronizarCarpeta(registro.getParent());
    }

    /** Un nombre de archivo sin carpetas (el registro nunca apunta fuera de su carpeta). */
    private static boolean nombreSimple(String nombre) {
        String limpio = nombre.strip();
        return !limpio.isEmpty() && !limpio.contains("/") && !limpio.contains("\\") && !limpio.equals("..")
                && !limpio.equals(".");
    }

    /** Todo quedó en disco: se sincroniza la carpeta, se retira el registro y se sincroniza otra vez. */
    private static void retirarRegistro(Path registro) throws IOException {
        CarpetaDatos.sincronizarCarpeta(registro.getParent());
        Files.delete(registro);
        CarpetaDatos.sincronizarCarpeta(registro.getParent());
    }

    // ---------- Pasos internos ----------

    /**
     * Pasos 1 y 2: vacía el WAL, cambia el diario a DELETE (SQLite lo niega si otra conexión la tiene abierta) y toma
     * el bloqueo exclusivo, que SQLite retiene hasta cerrar la conexión ({@code locking_mode=EXCLUSIVE}).
     */
    static Connection abrirExclusiva(Path base) throws OcupadaException, SQLException {
        Connection c = DriverManager.getConnection(url(base), configuracion(SQLiteConfig.TransactionMode.EXCLUSIVE)
                .toProperties());
        try (Statement s = c.createStatement()) {
            s.execute("PRAGMA wal_checkpoint(TRUNCATE)");
            String modo;
            try (ResultSet rs = s.executeQuery("PRAGMA journal_mode=DELETE")) {
                modo = rs.next() ? rs.getString(1) : "";
            }
            if (!"delete".equalsIgnoreCase(modo)) {
                throw new OcupadaException();
            }
            s.execute("PRAGMA locking_mode=EXCLUSIVE");
            // Una escritura real (la versión de usuario, con su mismo valor) obtiene el bloqueo exclusivo y lo retiene
            int versionUsuario;
            try (ResultSet rs = s.executeQuery("PRAGMA user_version")) {
                versionUsuario = rs.next() ? rs.getInt(1) : 0;
            }
            s.execute("BEGIN EXCLUSIVE");
            s.execute("PRAGMA user_version = " + versionUsuario);
            s.execute("COMMIT");
            return c;
        } catch (SQLException e) {
            c.close();
            if (esOcupada(e)) {
                throw new OcupadaException();
            }
            throw e;
        } catch (OcupadaException e) {
            c.close();
            throw e;
        }
    }

    private static boolean esOcupada(SQLException e) {
        String texto = String.valueOf(e.getMessage()).toLowerCase();
        return texto.contains("locked") || texto.contains("busy");
    }

    /** Paso 4: anota el traslado y renombra las tablas de operación, en una sola transacción. */
    private static void marcar(Connection c, String id, String rutaNueva) throws SQLException {
        try (Statement s = c.createStatement()) {
            s.execute("BEGIN EXCLUSIVE");
            try {
                for (String tabla : tablas(c, false)) {
                    s.execute("ALTER TABLE \"" + tabla + "\" RENAME TO \"" + tabla + SUFIJO + "\"");
                }
                // Una base sin esquema (p. ej. de cero bytes) también lleva la versión de la 1.0.0: así no migra
                if (!InspectorBase.existeTabla(s, "version_esquema")) {
                    s.execute("CREATE TABLE version_esquema (version INTEGER NOT NULL)");
                    s.execute("INSERT INTO version_esquema (version) VALUES (" + VERSION_1_0_0 + ")");
                }
                crearTablaTraslado(c, id, rutaNueva);
                s.execute("COMMIT");
            } catch (SQLException e) {
                s.execute("ROLLBACK");
                throw e;
            }
        }
    }

    private static void crearTablaTraslado(Connection c, String id, String rutaNueva) throws SQLException {
        try (Statement s = c.createStatement()) {
            s.execute("CREATE TABLE traslado (id TEXT NOT NULL, ruta_nueva TEXT NOT NULL, "
                    + "en TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO traslado (id, ruta_nueva) VALUES (?, ?)")) {
            ps.setString(1, id);
            ps.setString(2, rutaNueva);
            ps.executeUpdate();
        }
    }

    /**
     * Tablas de operación (todas menos {@code version_esquema}, {@code traslado} y las internas de SQLite).
     *
     * @param trasladadas true: solo las ya renombradas; false: solo las que aún no
     */
    private static List<String> tablas(Connection c, boolean trasladadas) throws SQLException {
        List<String> nombres = new ArrayList<>();
        try (Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("SELECT name FROM sqlite_master WHERE type = 'table' "
                     + "AND name NOT LIKE 'sqlite_%' AND name NOT IN ('version_esquema', 'traslado')")) {
            while (rs.next()) {
                String nombre = rs.getString(1);
                if (nombre.endsWith(SUFIJO) == trasladadas) {
                    nombres.add(nombre);
                }
            }
        }
        return nombres;
    }

    /** Graba en la copia el identificador del traslado del que salió. */
    private static void grabarOrigen(Path copia, String id) throws SQLException {
        try (Connection c = DriverManager.getConnection(url(copia)); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE traslado_origen (id TEXT NOT NULL)");
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO traslado_origen (id) VALUES (?)")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
        }
    }

    private static boolean esCopiaValida(Path copia, String id) {
        InspectorBase.Info info = InspectorBase.inspeccionarCompleta(copia);
        return info.legible() && info.completa() && !info.marcada() && id.equals(info.idOrigen());
    }

    /** Mueve de un paso sin reemplazar: si el destino ya existe, falla. */
    private static void publicarSinReemplazar(Path origen, Path destino) throws IOException {
        if (Files.exists(destino)) {
            throw new FileAlreadyExistsException(destino.toString());
        }
        Files.move(origen, destino, StandardCopyOption.ATOMIC_MOVE);
    }

    private static void escribirSincronizado(Path archivo, String texto) throws IOException {
        Files.writeString(archivo, texto, StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE, StandardOpenOption.SYNC);
        CarpetaDatos.privado(archivo);
    }

    /** Crea un archivo vacío ya privado (600) antes de que SQLite escriba en él. */
    public static void crearArchivoPrivado(Path archivo) throws IOException {
        if (Files.exists(archivo)) {
            return;
        }
        if (CarpetaDatos.admitePermisosPrivados(archivo.getParent())) {
            Files.createFile(archivo, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        } else {
            Files.createFile(archivo);
        }
    }

    private static String url(Path base) {
        return "jdbc:sqlite:" + base.toAbsolutePath();
    }

    private static SQLiteConfig configuracion(SQLiteConfig.TransactionMode modo) {
        SQLiteConfig config = new SQLiteConfig();
        config.setBusyTimeout(2000);
        config.setTransactionMode(modo);
        return config;
    }
}
