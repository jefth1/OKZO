package com.pos.core.datos;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.stream.Stream;

/**
 * Archivos de OKZO en la computadora (por omisión {@code ~/.okzo}).
 *
 * <ul>
 *   <li>{@code okzo.db}: ruta de la 1.0.0. Desde la 1.0.1 solo guarda la <b>marca</b> de traslado, para que una copia
 *       vieja de OKZO falle en lugar de crear una tienda aparte.</li>
 *   <li>{@code datos/okzo.db}: la base vigente.</li>
 *   <li>{@code datos/traslado-en-curso}: existe solo mientras se traslada la base vieja.</li>
 *   <li>{@code instalada}: rastro de que la 1.0.1 ya terminó su primer arranque.</li>
 *   <li>{@code respaldos/}, {@code restauraciones.log}: respaldos y su registro.</li>
 *   <li>{@code okzo.lock}: candado de una sola instancia.</li>
 * </ul>
 */
public final class CarpetaDatos {

    private final Path raiz;

    public CarpetaDatos(Path raiz) {
        this.raiz = raiz.toAbsolutePath();
    }

    /** Carpeta del usuario: {@code ~/.okzo}. */
    public static CarpetaDatos predeterminada() {
        return new CarpetaDatos(Path.of(System.getProperty("user.home"), ".okzo"));
    }

    public Path raiz() {
        return raiz;
    }

    public Path vieja() {
        return raiz.resolve("okzo.db");
    }

    public Path datos() {
        return raiz.resolve("datos");
    }

    public Path vigente() {
        return datos().resolve("okzo.db");
    }

    public Path enCurso() {
        return datos().resolve("traslado-en-curso");
    }

    /** Copia temporal del traslado, antes de publicarla como vigente. */
    public Path temporalTraslado() {
        return datos().resolve("okzo.db.traslado-tmp");
    }

    /**
     * Marca de que la base vigente se creó vacía a propósito (instalación nueva o «empezar de cero»). Sin ella, una base
     * vigente vacía (p. ej. truncada a cero bytes) no se acepta. Se borra cuando la base ya tiene su esquema.
     */
    public Path baseNueva() {
        return datos().resolve("base-nueva");
    }

    /** Destino de un apartado que empezó (base, WAL y SHM se mueven juntos; si se interrumpe, se completa). */
    public Path apartadoEnCurso() {
        return datos().resolve("apartado-en-curso");
    }

    public Path instalada() {
        return raiz.resolve("instalada");
    }

    public Path respaldos() {
        return raiz.resolve("respaldos");
    }

    public Path registroRestauraciones() {
        return raiz.resolve("restauraciones.log");
    }

    public Path candado() {
        return raiz.resolve("okzo.lock");
    }

    /**
     * Rastro de que la 1.0.1 ya se usó en esta computadora: la marca {@code instalada}, algún respaldo automático o el
     * registro de restauraciones. Con rastro, OKZO nunca crea una tienda vacía ni traslada sola una base vieja.
     */
    public boolean hayRastro() {
        if (Files.exists(instalada()) || Files.exists(registroRestauraciones())) {
            return true;
        }
        if (!Files.isDirectory(respaldos())) {
            return false;
        }
        try (Stream<Path> archivos = Files.list(respaldos())) {
            return archivos.anyMatch(p -> p.getFileName().toString().endsWith(".db"));
        } catch (IOException e) {
            return true; // sin poder leer la carpeta, se asume que hubo uso previo (lo prudente)
        }
    }

    /** Crea la carpeta (y las intermedias) con permisos privados. */
    public static void crearPrivada(Path carpeta) throws IOException {
        Files.createDirectories(carpeta);
        privada(carpeta);
    }

    /** Carpeta solo para el usuario (700) donde el sistema lo permite (en Windows ya lo es la del usuario). */
    public static void privada(Path carpeta) throws IOException {
        PosixFileAttributeView vista = Files.getFileAttributeView(carpeta, PosixFileAttributeView.class);
        if (vista != null) {
            vista.setPermissions(PosixFilePermissions.fromString("rwx------"));
        }
    }

    /** Archivo solo para el usuario (600) donde el sistema lo permite. */
    public static void privado(Path archivo) throws IOException {
        PosixFileAttributeView vista = Files.getFileAttributeView(archivo, PosixFileAttributeView.class);
        if (vista != null && Files.exists(archivo)) {
            vista.setPermissions(PosixFilePermissions.fromString("rw-------"));
        }
    }

    /** true si el sistema de archivos admite permisos POSIX (Linux; no FAT ni Windows). */
    public static boolean admitePermisosPrivados(Path carpeta) {
        return Files.getFileAttributeView(carpeta, PosixFileAttributeView.class) != null;
    }

    /** Fuerza al disco el contenido de un archivo. */
    public static void sincronizarArchivo(Path archivo) throws IOException {
        try (FileChannel canal = FileChannel.open(archivo, StandardOpenOption.WRITE)) {
            canal.force(true);
        }
    }

    /**
     * Fuerza al disco la carpeta: en Linux un nombre nuevo (archivo creado, movido o borrado) solo queda guardado al
     * sincronizar su carpeta. En Windows no se puede abrir una carpeta así; NTFS ya registra el cambio en su diario.
     *
     * @throws IOException si no se pudo sincronizar (fuera de Windows): el paso siguiente no debe darse por seguro
     */
    public static void sincronizarCarpeta(Path carpeta) throws IOException {
        if (WINDOWS) {
            return;
        }
        try (FileChannel canal = FileChannel.open(carpeta, StandardOpenOption.READ)) {
            canal.force(true);
        }
    }

    private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase().contains("win");
}
