package com.pos.core.datos;

import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.sqlite.SQLiteConfig;

/**
 * Restauración pendiente (1.0.1 · G1c): la copia ya preparada espera junto a la base hasta el siguiente arranque, y se
 * instala con el candado de OKZO tomado y antes de conectar.
 *
 * <p>Archivos en una carpeta privada de cada base, junto a ella ({@code .okzo.db.restauracion/}, mismo sistema de
 * archivos): {@code pendiente.db} (la copia, en un solo archivo), {@code marca} y los temporales de preparación. Nada
 * fuera de esa carpeta se borra al limpiar, y dos bases de la misma carpeta nunca comparten restauración. La marca se publica al final: sin ella, la copia es de una preparación que
 * se cortó y se borra. La marca lleva el detalle (primera línea) y datos {@code clave=valor}: la huella SHA-256 de la
 * copia y la fase de la instalación, para seguir donde quedó si se interrumpe.
 *
 * <p>Instalar = verificar la copia (huella, esquema, tienda y jefe) y revisar la base actual: si está ocupada, sin
 * acceso o es de una versión más nueva, la restauración se <b>aplaza</b> sin tocar nada y el arranque lo avisa (no se
 * abre la base). Si no, con la base tomada en exclusiva se guarda una copia completa en {@code okzo-reemplazada-<fecha>/}
 * y la restaurada la reemplaza de un paso (la base nunca se borra antes: o está la anterior o la restaurada). Una copia
 * que no pasa la verificación se aparta como {@code restauracion-fallida-<fecha>.db} y se sigue con la base vigente.
 *
 * <p>También guarda, fuera de la base, los folios ya reservados por restauraciones ({@code folios-reservados}): así
 * recuperar dos veces el mismo respaldo en esta computadora nunca repite una serie de folios.
 */
public final class Restauracion {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter FECHA_ARCHIVO = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase().contains("win");
    private static final String PREFIJO_REEMPLAZADA = "okzo-reemplazada-";
    /** Primera versión del esquema con identificador de tienda: toda copia preparada por la 1.0.1 la tiene. */
    private static final int VERSION_MINIMA = 9;
    /** Diarios de SQLite que acompañan a una base: nunca se separan de ella ni se le pegan a otra. */
    private static final List<String> DIARIOS = List.of("-wal", "-shm", "-journal");

    /** Cómo terminó un arranque con restauración pendiente. */
    public enum Estado {
        /** Se instaló. */
        INSTALADA,
        /** No se instaló: la copia no pasó la verificación (se apartó) o ya no estaba. La base no cambió. */
        FALLIDA,
        /** Aplazada: la base actual está en uso por otro programa. Sigue pendiente; no se abre la base. */
        OCUPADA,
        /** Aplazada: no hay permiso para leer la base actual. Sigue pendiente. */
        SIN_ACCESO,
        /** Aplazada: la base actual es de una versión más nueva de OKZO. Sigue pendiente. */
        VERSION_NUEVA
    }

    /**
     * @param detalle qué se restauraba
     * @param carpeta instalada: carpeta donde quedó la base anterior (null si no había base); fallida: la copia apartada
     *                (null si ya no estaba); aplazada: null
     */
    public record Instalacion(Estado estado, String detalle, Path carpeta) {
        public boolean instalada() {
            return estado == Estado.INSTALADA;
        }

        /** Sigue pendiente porque la base actual no se puede reemplazar todavía. */
        public boolean aplazada() {
            return estado == Estado.OCUPADA || estado == Estado.SIN_ACCESO || estado == Estado.VERSION_NUEVA;
        }
    }

    private Restauracion() {
    }

    // ---------- Archivos (carpeta privada de cada base, con su nombre completo) ----------

    private static final String PREFIJO_PREPARANDO = "preparando-";

    /** Carpeta privada de la restauración de esta base: {@code .okzo.db.restauracion/} junto a ella. */
    public static Path carpetaRestauracion(Path base) {
        return base.toAbsolutePath().resolveSibling("." + base.getFileName() + ".restauracion");
    }

    /** La copia pendiente. */
    public static Path archivoPendiente(Path base) {
        return carpetaRestauracion(base).resolve("pendiente.db");
    }

    /** La marca. */
    public static Path archivoMarca(Path base) {
        return carpetaRestauracion(base).resolve("marca");
    }

    /** Un temporal nuevo para preparar una copia (crea la carpeta privada si falta). */
    public static Path nuevoTemporal(Path base) throws IOException {
        return privadaSegura(base, true).resolve(PREFIJO_PREPARANDO + UUID.randomUUID() + ".tmp");
    }

    /**
     * La carpeta privada, comprobada: un directorio real (sin seguir enlaces; tampoco una unión de NTFS) cuya ruta real
     * es exactamente la esperada junto a la base. Así ni la limpieza ni los permisos tocan nunca otro directorio.
     *
     * @param crear crearla si no existe
     * @return la carpeta, o null si no existe y no se pidió crearla
     * @throws IOException si existe pero no es una carpeta propia
     */
    private static Path privadaSegura(Path base, boolean crear) throws IOException {
        Path privada = carpetaRestauracion(base);
        if (!Files.exists(privada, LinkOption.NOFOLLOW_LINKS)) {
            if (!crear) {
                return null;
            }
            CarpetaDatos.crearPrivada(privada);
        }
        BasicFileAttributes a = Files.readAttributes(privada, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (!a.isDirectory() || a.isOther() || a.isSymbolicLink() || !privada.toRealPath()
                .equals(privada.getParent().toRealPath().resolve(privada.getFileName().toString()))) {
            throw new IOException("La carpeta de restauración no es una carpeta propia de OKZO: " + privada);
        }
        return privada;
    }

    /** Ruta completa y real de la base (su carpeta resuelta, aunque la base aún no exista): el destino de la marca. */
    static String destinoDe(Path base) throws IOException {
        return base.toAbsolutePath().getParent().toRealPath().resolve(base.getFileName().toString()).toString();
    }

    /**
     * El destino tal cual, en Base64 (UTF-8): una ruta con espacios al final o saltos de línea se guarda y se compara
     * exacta, sin recortes ni cortes de línea.
     */
    static String destinoCodificado(Path base) throws IOException {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(destinoDe(base).getBytes(StandardCharsets.UTF_8));
    }

    /** Copia que no pasó la verificación: visible junto a la base para revisarla ({@code okzo.db.restauracion-fallida-…}). */
    private static String prefijoFallida(Path base) {
        return base.getFileName() + ".restauracion-fallida-";
    }

    static Path pendiente(Path base) {
        return archivoPendiente(base);
    }

    static Path marca(Path base) {
        return archivoMarca(base);
    }

    static Path temporalMarca(Path base) {
        return carpetaRestauracion(base).resolve("marca.tmp");
    }

    static Path reservados(Path base) {
        return base.resolveSibling("folios-reservados");
    }

    /**
     * Deja la copia preparada como restauración pendiente. Si falla antes de publicar la marca, no queda nada pendiente
     * (se quita la copia movida). Una vez publicada la marca, la restauración queda hecha aunque falle la
     * sincronización final.
     *
     * @param temporal copia preparada (en la misma carpeta que la base, en un solo archivo)
     * @param detalle  qué se restaura (va al registro de restauraciones al instalar)
     * @throws IOException si no quedó pendiente (la base actual no cambia)
     */
    public static void fijarPendiente(Path temporal, Path base, String detalle) throws IOException {
        Path carpeta = privadaSegura(base, true);
        Path pendiente = pendiente(base);
        Path temporalMarca = temporalMarca(base);
        try {
            // Una marca de una restauración anterior no debe quedar apuntando a esta copia si se corta a la mitad
            Files.deleteIfExists(marca(base));
            String huella = huella(temporal);
            Files.move(temporal, pendiente, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            CarpetaDatos.sincronizarCarpeta(carpeta);
            Map<String, String> datos = new LinkedHashMap<>();
            datos.put("destino", destinoCodificado(base));
            datos.put("huella", huella);
            escribirSincronizado(temporalMarca, textoMarca(detalle, datos));
            Files.move(temporalMarca, marca(base), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException e) {
            // Sin marca no hay restauración: se quita lo que alcanzó a quedar
            Files.deleteIfExists(temporalMarca);
            Files.deleteIfExists(pendiente);
            throw e;
        }
        try {
            CarpetaDatos.sincronizarCarpeta(carpeta);
        } catch (IOException e) {
            // La marca ya está publicada: la restauración se instalará al abrir (solo falta la sincronización)
            e.printStackTrace();
        }
    }

    // ---------- Folios reservados ----------

    /**
     * Mayor folio mínimo que ya se reservó en esta computadora (0 si ninguno). Se usa cuando no hay base que
     * reemplazar: la serie nueva empieza después de cualquier serie ya dada aquí.
     *
     * @throws IOException si el archivo existe y no se puede leer (no se debe adivinar)
     */
    public static long folioReservado(Path base) throws IOException {
        long mayor = 0;
        for (String valor : leerReservas(reservados(base)).values()) {
            try {
                mayor = Math.max(mayor, Long.parseLong(valor));
            } catch (NumberFormatException ignorada) {
                // una línea rara no baja la reserva: se ignora
            }
        }
        return mayor;
    }

    /**
     * Anota (sincronizado y de un paso) que la tienda {@code identificador} empieza sus folios en {@code minimo}. Se
     * llama antes de {@link #fijarPendiente}: si falla, no se restaura.
     */
    public static void reservarFolios(Path base, String identificador, long minimo) throws IOException {
        Path archivo = reservados(base);
        Map<String, String> lineas = leerReservas(archivo);
        long anterior = 0;
        try {
            anterior = Long.parseLong(lineas.getOrDefault(identificador, "0"));
        } catch (NumberFormatException ignorada) {
            // se reemplaza
        }
        lineas.put(identificador, Long.toString(Math.max(anterior, minimo)));
        StringBuilder texto = new StringBuilder();
        lineas.forEach((k, v) -> texto.append(k).append('=').append(v).append('\n'));
        Path temporal = archivo.resolveSibling(".folios-reservados.tmp");
        escribirSincronizado(temporal, texto.toString());
        Files.move(temporal, archivo, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        CarpetaDatos.sincronizarCarpeta(archivo.toAbsolutePath().getParent());
    }

    private static Map<String, String> leerReservas(Path archivo) throws IOException {
        Map<String, String> lineas = new LinkedHashMap<>();
        if (Files.exists(archivo)) {
            for (String linea : Files.readAllLines(archivo, StandardCharsets.UTF_8)) {
                int igual = linea.indexOf('=');
                if (igual > 0) {
                    lineas.put(linea.substring(0, igual).strip(), linea.substring(igual + 1).strip());
                }
            }
        }
        return lineas;
    }

    // ---------- Instalar ----------

    /** Lo que hace quien arranca justo después de instalar y antes de quitar la marca (puede repetirse). */
    @FunctionalInterface
    public interface AlInstalar {
        void ejecutar() throws IOException;
    }

    /**
     * Si hay una restauración pendiente, la instala. Llamar con el candado tomado, después de
     * {@link Traslado#completarApartado} y antes de abrir la base.
     *
     * @param registro        registro de restauraciones (fuera de la base)
     * @param versionConocida versión de esquema que conoce esta versión de OKZO
     * @param alInstalar      se ejecuta con la copia ya en su lugar y antes de quitar la marca (si se corta, se repite)
     * @return cómo terminó; vacío si no había nada pendiente. Si está aplazada, quien arranca no debe abrir la base.
     * @throws IOException si falla un paso (nada se pierde; se sigue al abrir otra vez)
     */
    public static Optional<Instalacion> instalarSiHay(Path base, Path registro, int versionConocida,
                                                      AlInstalar alInstalar) throws IOException {
        Path marca = marca(base);
        Path pendiente = pendiente(base);
        Path carpeta = base.toAbsolutePath().getParent();
        Path privada;
        try {
            privada = privadaSegura(base, false);
        } catch (IOException e) {
            // Un enlace u otra cosa en lugar de la carpeta: no se sigue ni se limpia nada (nada se instala)
            e.printStackTrace();
            return Optional.empty();
        }
        if (privada == null) {
            return Optional.empty();
        }
        borrarTemporales(base); // de una preparación que no se confirmó (la otra ventana ya no existe: hay candado)
        if (!Files.exists(marca)) {
            if (Files.deleteIfExists(pendiente)) { // preparación cortada antes de confirmar: no es una restauración
                CarpetaDatos.sincronizarCarpeta(privada);
            }
            return Optional.empty();
        }
        List<String> lineas = Files.readAllLines(marca, StandardCharsets.UTF_8);
        String detalle = lineas.isEmpty() ? "" : lineas.get(0).strip();
        Map<String, String> datos = datos(lineas);
        String huella = datos.get("huella");
        if (!destinoCodificado(base).equals(datos.get("destino"))) {
            // La marca no es de esta base (alterada o copiada): no se instala nada en ella
            huella = null;
        }

        if ("fallida".equals(datos.get("fase"))) { // se cortó al apartar una copia mala
            Path apartada = nombreSimple(carpeta, datos.get("copia"), prefijoFallida(base));
            if (apartada != null && Files.exists(pendiente)) {
                Files.move(pendiente, apartada, StandardCopyOption.ATOMIC_MOVE);
            }
            return Optional.of(terminarFallida(marca, carpeta, registro, detalle, apartada));
        }
        Path anterior = nombreSimple(carpeta, datos.get("anterior"), PREFIJO_REEMPLAZADA);
        if (Files.exists(pendiente)) {
            if (huella == null || !huella.equals(huella(pendiente)) || !copiaValida(pendiente, versionConocida)) {
                // (sin destino correcto la huella es null: se aparta sin instalar)
                Path apartada = carpeta.resolve(prefijoFallida(base) + LocalDateTime.now().format(FECHA_ARCHIVO) + ".db");
                publicarMarca(base, detalle, conDatos(datos, "fase", "fallida", "copia", apartada.getFileName()));
                Files.move(pendiente, apartada, StandardCopyOption.ATOMIC_MOVE);
                return Optional.of(terminarFallida(marca, carpeta, registro, detalle, apartada));
            }
            // Una sola inspección decide: aplazar, tomarla en exclusiva (sana) o guardarla tal cual (dañada)
            InspectorBase.Info actual = InspectorBase.inspeccionar(base);
            switch (actual.estado()) {
                case BLOQUEADA -> {
                    return Optional.of(new Instalacion(Estado.OCUPADA, detalle, null)); // sigue pendiente
                }
                case SIN_ACCESO -> {
                    return Optional.of(new Instalacion(Estado.SIN_ACCESO, detalle, null));
                }
                case LEGIBLE -> {
                    if (actual.version() > versionConocida) {
                        return Optional.of(new Instalacion(Estado.VERSION_NUEVA, detalle, null));
                    }
                    Optional<Path> aparte = reemplazarTomada(base, pendiente, detalle, datos, anterior);
                    if (aparte.isEmpty()) {
                        return Optional.of(new Instalacion(Estado.OCUPADA, detalle, null));
                    }
                    anterior = aparte.get();
                }
                case ILEGIBLE -> {
                    anterior = guardarAparte(base, detalle, datos, anterior, null); // dañada: tal cual, con diarios
                    reemplazar(pendiente, base);
                }
                default -> reemplazar(pendiente, base); // no hay base
            }
        } else if (huella == null || !Files.exists(base) || !huella.equals(huella(base))) {
            // Sin copia pendiente y la base no es la restaurada: no se instaló (no se dice que sí)
            return Optional.of(terminarFallida(marca, carpeta, registro, detalle, null));
        }
        // Instalada (ahora, o en un arranque que se cortó después de reemplazar)
        alInstalar.ejecutar();
        anotarSinDetener(registro, "Restauración instalada: " + detalle
                + (anterior == null ? "" : " · base anterior en " + anterior.getFileName()));
        Files.delete(marca);
        sincronizarSinDetener(privada);
        return Optional.of(new Instalacion(Estado.INSTALADA, detalle, anterior));
    }

    /**
     * Base sana: se toma en exclusiva (sin WAL, {@code BEGIN EXCLUSIVE}), se guarda su copia y la restaurada la
     * reemplaza. La base se lee por un canal que se cierra <b>después</b> de reemplazarla: en Linux, cerrar cualquier
     * descriptor del archivo suelta los bloqueos POSIX de todo el proceso, también los de SQLite. En Linux se reemplaza
     * con la base aún tomada; en Windows (no se reemplaza un archivo abierto) justo al soltarla, con el candado de
     * instancia tomado.
     *
     * @return la carpeta con la base anterior, o vacío si no se pudo tomar en exclusiva (queda pendiente, sin tocar nada)
     */
    private static Optional<Path> reemplazarTomada(Path base, Path pendiente, String detalle, Map<String, String> datos,
                                                   Path anotada) throws IOException {
        Connection c;
        try {
            c = Traslado.abrirExclusiva(base);
        } catch (Traslado.OcupadaException e) {
            return Optional.empty();
        } catch (SQLException e) {
            e.printStackTrace(); // no se pudo tomar en exclusiva: se aplaza como ocupada
            return Optional.empty();
        }
        FileChannel lectura = null;
        boolean reemplazada = false;
        Path anterior;
        try {
            try (Statement s = c.createStatement()) {
                s.execute("BEGIN EXCLUSIVE"); // nadie escribe desde aquí hasta reemplazarla
            } catch (SQLException e) {
                return Optional.empty();
            }
            lectura = FileChannel.open(base, StandardOpenOption.READ);
            anterior = guardarAparte(base, detalle, datos, anotada, lectura);
            if (!WINDOWS) {
                reemplazar(pendiente, base);
                reemplazada = true;
            }
        } finally {
            cerrarSinDetener(c); // ya instalada o sin cambios: un error al cerrar no cambia el resultado
            cerrarSinDetener(lectura);
        }
        if (!reemplazada) {
            reemplazar(pendiente, base);
        }
        return Optional.of(anterior);
    }

    private static void cerrarSinDetener(AutoCloseable recurso) {
        if (recurso == null) {
            return;
        }
        try {
            recurso.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * La copia pendiente es una base de OKZO preparada por esta versión (o una anterior de la 1.0.1): con datos,
     * completa, con esquema entre V9 y el conocido, con tienda y con al menos un jefe activo.
     */
    private static boolean copiaValida(Path copia, int versionConocida) {
        InspectorBase.Info info = InspectorBase.inspeccionarCompleta(copia);
        if (!info.legible() || info.vacia() || !info.completa() || info.version() < VERSION_MINIMA
                || info.version() > versionConocida) {
            return false;
        }
        SQLiteConfig soloLectura = new SQLiteConfig();
        soloLectura.setReadOnly(true);
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + copia.toAbsolutePath(),
                soloLectura.toProperties());
             Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("SELECT (SELECT COUNT(*) FROM tienda WHERE id = 1), "
                     + "(SELECT COUNT(*) FROM usuarios WHERE rol = 'ADMINISTRADOR' AND activo = 1)")) {
            return rs.next() && rs.getInt(1) == 1 && rs.getInt(2) > 0;
        } catch (SQLException e) {
            return false;
        }
    }

    /**
     * Guarda una copia completa de la base actual en una carpeta {@code okzo-reemplazada-<fecha>/} (la anotada en la
     * marca si se cortó antes, o una nueva). La base no se borra: después la reemplaza la restaurada.
     *
     * @param lectura canal ya abierto de la base tomada en exclusiva (sin diarios), o null para una base dañada: se
     *                copia tal cual con sus {@code -wal}, {@code -shm} y {@code -journal}
     */
    private static Path guardarAparte(Path base, String detalle, Map<String, String> datos, Path anotada,
                                      FileChannel lectura) throws IOException {
        Path carpeta = base.toAbsolutePath().getParent();
        Path destino = anotada != null && Files.isDirectory(anotada) ? anotada : nuevaCarpeta(carpeta);
        publicarMarca(base, detalle, conDatos(datos, "fase", "apartando", "anterior", destino.getFileName()));
        Path copiaBase = destino.resolve(base.getFileName());
        if (lectura != null) {
            try (FileChannel escritura = FileChannel.open(copiaBase, StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
                long tam = lectura.size();
                for (long hecho = 0; hecho < tam; ) {
                    hecho += lectura.transferTo(hecho, tam - hecho, escritura);
                }
                escritura.force(true);
            }
            CarpetaDatos.privado(copiaBase);
        } else {
            List<String> todos = new ArrayList<>(List.of(""));
            todos.addAll(DIARIOS);
            for (String extra : todos) {
                Path origen = Path.of(base + extra);
                if (Files.exists(origen)) {
                    Path copia = destino.resolve(base.getFileName() + extra);
                    Files.copy(origen, copia, StandardCopyOption.REPLACE_EXISTING);
                    CarpetaDatos.privado(copia);
                    CarpetaDatos.sincronizarArchivo(copia);
                }
            }
        }
        CarpetaDatos.sincronizarCarpeta(destino);
        // La entrada de la carpeta apartada debe ser durable antes de reemplazar la base (si falla, no se reemplaza)
        CarpetaDatos.sincronizarCarpeta(carpeta);
        publicarMarca(base, detalle, conDatos(datos, "fase", "instalando", "anterior", destino.getFileName()));
        return destino;
    }

    private static Path nuevaCarpeta(Path carpeta) throws IOException {
        String nombre = PREFIJO_REEMPLAZADA + LocalDateTime.now().format(FECHA_ARCHIVO);
        Path destino = carpeta.resolve(nombre);
        for (int i = 2; Files.exists(destino); i++) {
            destino = carpeta.resolve(nombre + "-" + i);
        }
        CarpetaDatos.crearPrivada(destino);
        CarpetaDatos.sincronizarCarpeta(carpeta);
        return destino;
    }

    /** La restaurada ocupa el lugar de la base de un paso; un diario suelto de la anterior se aparta antes. */
    private static void reemplazar(Path pendiente, Path base) throws IOException {
        apartarSueltos(base);
        Files.move(pendiente, base, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        CarpetaDatos.sincronizarCarpeta(base.toAbsolutePath().getParent());
        CarpetaDatos.sincronizarCarpeta(pendiente.getParent());
    }

    private static Instalacion terminarFallida(Path marca, Path carpeta, Path registro, String detalle, Path apartada)
            throws IOException {
        anotarSinDetener(registro, "Restauración NO instalada ("
                + (apartada == null ? "la copia pendiente ya no estaba" : "la copia no pasó la verificación; quedó en "
                + apartada.getFileName()) + "): " + detalle);
        Files.deleteIfExists(marca);
        sincronizarSinDetener(marca.getParent());
        sincronizarSinDetener(carpeta);
        return new Instalacion(Estado.FALLIDA, detalle, apartada);
    }

    // ---------- Marca ----------

    private static String textoMarca(String detalle, Map<String, String> datos) {
        StringBuilder texto = new StringBuilder(detalle.replace('\n', ' ')).append('\n');
        datos.forEach((k, v) -> texto.append(k).append('=').append(v).append('\n'));
        return texto.toString();
    }

    /** Reescribe la marca (de un paso, sincronizada) conservando destino y huella. */
    private static void publicarMarca(Path base, String detalle, Map<String, String> datos) throws IOException {
        Path temporal = temporalMarca(base);
        escribirSincronizado(temporal, textoMarca(detalle, datos));
        Files.move(temporal, marca(base), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        CarpetaDatos.sincronizarCarpeta(carpetaRestauracion(base));
    }

    private static Map<String, String> conDatos(Map<String, String> datos, String k1, String v1, String k2, Path v2) {
        Map<String, String> nuevos = new LinkedHashMap<>();
        for (String clave : List.of("destino", "huella")) {
            if (datos.containsKey(clave)) {
                nuevos.put(clave, datos.get(clave));
            }
        }
        nuevos.put(k1, v1);
        nuevos.put(k2, v2.toString());
        return nuevos;
    }

    private static Map<String, String> datos(List<String> lineas) {
        Map<String, String> datos = new LinkedHashMap<>();
        for (String linea : lineas.subList(Math.min(1, lineas.size()), lineas.size())) {
            int igual = linea.indexOf('=');
            if (igual > 0) {
                datos.put(linea.substring(0, igual).strip(), linea.substring(igual + 1).strip());
            }
        }
        return datos;
    }

    /** Un nombre simple de esta carpeta con el prefijo esperado (de la marca, que podría estar alterada), o null. */
    private static Path nombreSimple(Path carpeta, String nombre, String prefijo) {
        if (nombre == null || !nombre.startsWith(prefijo) || nombre.contains("/") || nombre.contains("\\")
                || nombre.contains("..")) {
            return null;
        }
        return carpeta.resolve(nombre);
    }

    /** SHA-256 del archivo, en hexadecimal: identifica la copia preparada. */
    static String huella(Path archivo) throws IOException {
        try (InputStream in = Files.newInputStream(archivo)) {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] bloque = new byte[1 << 16];
            for (int n; (n = in.read(bloque)) > 0; ) {
                sha.update(bloque, 0, n);
            }
            return HexFormat.of().formatHex(sha.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------- Apoyo ----------

    /**
     * Borra los temporales de preparaciones que no se confirmaron (copias completas de una base: no deben quedar). Solo
     * dentro de la carpeta privada de esta base y solo los nombres que genera {@link #nuevoTemporal}.
     */
    private static void borrarTemporales(Path base) throws IOException {
        Path carpeta = carpetaRestauracion(base);
        if (!Files.isDirectory(carpeta)) {
            return;
        }
        List<Path> sobrantes = new ArrayList<>();
        try (DirectoryStream<Path> d = Files.newDirectoryStream(carpeta, PREFIJO_PREPARANDO + "*")) {
            d.forEach(sobrantes::add);
        }
        sobrantes.add(temporalMarca(base));
        boolean alguno = false;
        for (Path p : sobrantes) {
            alguno |= Files.deleteIfExists(p);
        }
        if (alguno) {
            CarpetaDatos.sincronizarCarpeta(carpeta);
        }
    }

    /**
     * Un {@code -wal}, {@code -shm} o {@code -journal} de la base anterior se le pegaría a la copia nueva (SQLite
     * aplicaría páginas de otra base): se renombran (no se borran) antes de reemplazar.
     */
    private static void apartarSueltos(Path base) throws IOException {
        String sufijo = ".suelto-" + LocalDateTime.now().format(FECHA_ARCHIVO);
        boolean alguno = false;
        for (String extra : DIARIOS) {
            Path suelto = Path.of(base + extra);
            if (Files.exists(suelto)) {
                Files.move(suelto, Path.of(suelto + sufijo), StandardCopyOption.REPLACE_EXISTING);
                alguno = true;
            }
        }
        if (alguno) {
            CarpetaDatos.sincronizarCarpeta(base.toAbsolutePath().getParent());
        }
    }

    /** Una línea en el registro de restauraciones (fuera de la base). Si no se puede escribir, no detiene el arranque. */
    private static void anotarSinDetener(Path registro, String texto) {
        try {
            Files.createDirectories(registro.toAbsolutePath().getParent());
            Files.writeString(registro, LocalDateTime.now().format(FECHA) + " · " + texto + System.lineSeparator(),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND,
                    StandardOpenOption.WRITE, StandardOpenOption.SYNC);
            CarpetaDatos.privado(registro);
        } catch (IOException | RuntimeException e) {
            e.printStackTrace();
        }
    }

    private static void sincronizarSinDetener(Path carpeta) {
        try {
            CarpetaDatos.sincronizarCarpeta(carpeta);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static void escribirSincronizado(Path archivo, String texto) throws IOException {
        Files.writeString(archivo, texto, StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE, StandardOpenOption.SYNC);
        CarpetaDatos.privado(archivo);
    }
}
