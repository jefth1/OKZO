package com.pos.core.actualizacion;

import com.pos.core.datos.CarpetaDatos;
import com.pos.core.service.ValidacionException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Properties;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLException;
import javax.net.ssl.TrustManagerFactory;

/**
 * Busca, descarga e instala la versión nueva de OKZO publicada en GitHub.
 *
 * <p>Un programa no puede reemplazarse mientras corre: se descarga y se comprueba con OKZO abierto, y al final se deja
 * un <b>ayudante</b> (un script del sistema) que espera a que OKZO se cierre, instala y lo vuelve a abrir. Si algo
 * falla, queda la versión que había. Los datos de la tienda ({@code ~/.okzo/datos}) no se tocan.
 *
 * <p>De la tienda no se envía nada: solo se leen archivos públicos.
 */
public final class Actualizador {

    /** Para descargar a mano, cuando OKZO no puede hacerlo solo. */
    public static final String PAGINA = "https://github.com/jefth1/OKZO/releases/latest";
    /** GitHub siempre sirve aquí la última versión publicada. Otra dirección, solo para probar ({@code okzo.actualizaciones}). */
    private static final String PUBLICADAS = "https://github.com/jefth1/OKZO/releases/";
    private static final String MANIFIESTO = "okzo-actualizacion.properties";
    private static final int MAX_MANIFIESTO = 64 * 1024;

    private final Instalacion instalacion;
    private final URI publicadas;
    private final Path carpeta;

    public Actualizador(Instalacion instalacion, URI publicadas, Path carpeta) {
        this.instalacion = instalacion;
        this.publicadas = publicadas;
        this.carpeta = carpeta;
    }

    /** El de este OKZO; vacío si no es un paquete instalado. */
    public static Optional<Actualizador> deEstaComputadora() {
        return Instalacion.actual().map(i -> new Actualizador(i, direccion(System.getProperty("okzo.actualizaciones")),
                CarpetaDatos.predeterminada().raiz().resolve("actualizaciones")));
    }

    /** Fuera de esta misma computadora (pruebas), siempre cifrado. */
    static URI direccion(String otra) {
        URI uri = URI.create(otra == null || otra.isBlank() ? PUBLICADAS : otra);
        boolean local = "http".equals(uri.getScheme()) && ("127.0.0.1".equals(uri.getHost()) || "localhost".equals(uri.getHost()));
        if (!"https".equals(uri.getScheme()) && !local) {
            throw new IllegalArgumentException("La dirección de las actualizaciones debe ser https: " + otra);
        }
        return uri;
    }

    public Instalacion instalacion() {
        return instalacion;
    }

    // ---------- Buscar ----------

    /**
     * La versión publicada, si es más nueva que esta.
     *
     * @throws IOException si no hay internet o no se pudo leer
     */
    public Optional<VersionDisponible> buscar() throws IOException {
        Properties manifiesto = new Properties();
        try (InputStream in = abrir("latest/download/" + MANIFIESTO)) {
            byte[] leido = in.readNBytes(MAX_MANIFIESTO + 1);
            if (leido.length > MAX_MANIFIESTO) {
                throw new IOException("Manifiesto demasiado grande");
            }
            manifiesto.load(new InputStreamReader(new java.io.ByteArrayInputStream(leido), StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
            throw new IOException("Manifiesto ilegible", e);
        }
        return VersionDisponible.leer(manifiesto, instalacion.paquete())
                .filter(v -> v.version().compareTo(instalacion.version()) > 0);
    }

    private InputStream abrir(String ruta) throws IOException {
        try {
            return abrir(ruta, null);
        } catch (SSLException e) {
            // Muchos antivirus revisan las conexiones con su propio certificado: está en Windows, pero no en el Java
            // que trae OKZO. Se confía en lo mismo que el navegador de esa computadora
            SSLContext deWindows = certificadosDeWindows();
            if (deWindows == null) {
                throw e;
            }
            return abrir(ruta, deWindows);
        }
    }

    private InputStream abrir(String ruta, SSLContext certificados) throws IOException {
        HttpURLConnection c = (HttpURLConnection) publicadas.resolve(ruta).toURL().openConnection();
        if (certificados != null && c instanceof HttpsURLConnection segura) {
            segura.setSSLSocketFactory(certificados.getSocketFactory());
        }
        c.setConnectTimeout(15_000);
        c.setReadTimeout(30_000);
        c.setUseCaches(false);
        c.setRequestProperty("User-Agent", "OKZO/" + instalacion.version());
        int codigo = c.getResponseCode(); // sigue las redirecciones de GitHub (https → https)
        if (codigo != HttpURLConnection.HTTP_OK) {
            c.disconnect();
            throw new IOException("Respuesta " + codigo + " al leer " + ruta);
        }
        return c.getInputStream();
    }

    private SSLContext certificadosDeWindows() {
        if (!instalacion.paquete().windows()) {
            return null;
        }
        try {
            KeyStore raices = KeyStore.getInstance("Windows-ROOT");
            raices.load(null, null);
            TrustManagerFactory confianza = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            confianza.init(raices);
            SSLContext contexto = SSLContext.getInstance("TLS");
            contexto.init(null, confianza.getTrustManagers(), null);
            return contexto;
        } catch (GeneralSecurityException | IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    // ---------- Descargar ----------

    /**
     * Descarga el paquete y lo deja listo para instalarse. No cambia nada de OKZO todavía.
     *
     * @param avance    de 0 a 1 (se llama fuera del hilo de la pantalla)
     * @param cancelado se consulta durante la descarga
     * @return vacío si se canceló
     * @throws ValidacionException con qué pasó y qué hacer, si no se pudo
     */
    public Optional<Preparada> descargar(VersionDisponible v, DoubleConsumer avance, BooleanSupplier cancelado) {
        try {
            CarpetaDatos.crearPrivada(carpeta);
            Path paquete = carpeta.resolve(v.archivo());
            if (!Files.isRegularFile(paquete) || !huella(paquete).equals(v.sha256())) { // ya bajó en un intento anterior
                if (!bajar(v, paquete, avance, cancelado)) {
                    return Optional.empty();
                }
            }
            avance.accept(1);
            Path nueva = instalacion.paquete().portable() ? descomprimir(v, paquete) : null;
            if (cancelado.getAsBoolean()) {
                if (nueva != null) {
                    borrar(nueva.getParent());
                }
                return Optional.empty();
            }
            return Optional.of(new Preparada(v, paquete, nueva));
        } catch (IOException e) {
            e.printStackTrace(); // el detalle técnico, a la consola
            throw new ValidacionException("No se pudo descargar la versión nueva. Revisa el internet y que haya espacio en "
                    + "el disco, y vuelve a intentarlo. OKZO sigue funcionando igual.");
        }
    }

    private boolean bajar(VersionDisponible v, Path destino, DoubleConsumer avance, BooleanSupplier cancelado)
            throws IOException {
        Path parcial = carpeta.resolve(v.archivo() + ".parcial");
        MessageDigest sha = sha256();
        long leidos = 0;
        try (InputStream in = abrir("download/v" + v.version() + "/" + v.archivo());
             OutputStream out = Files.newOutputStream(parcial)) {
            byte[] bloque = new byte[128 * 1024];
            for (int n = in.read(bloque); n >= 0; n = in.read(bloque)) {
                if (cancelado.getAsBoolean()) {
                    break;
                }
                leidos += n;
                if (leidos > v.tamano()) {
                    throw new IOException("La descarga es más grande de lo anunciado");
                }
                out.write(bloque, 0, n);
                sha.update(bloque, 0, n);
                avance.accept((double) leidos / v.tamano());
            }
        }
        if (cancelado.getAsBoolean()) {
            Files.deleteIfExists(parcial);
            return false;
        }
        if (leidos != v.tamano() || !HexFormat.of().formatHex(sha.digest()).equals(v.sha256())) {
            Files.deleteIfExists(parcial);
            throw new IOException("La descarga no coincide con lo publicado (" + leidos + " de " + v.tamano() + " bytes)");
        }
        Files.move(parcial, destino, StandardCopyOption.REPLACE_EXISTING);
        return true;
    }

    private static String huella(Path archivo) throws IOException {
        MessageDigest sha = sha256();
        try (InputStream in = Files.newInputStream(archivo)) {
            byte[] bloque = new byte[128 * 1024];
            for (int n = in.read(bloque); n >= 0; n = in.read(bloque)) {
                sha.update(bloque, 0, n);
            }
        }
        return HexFormat.of().formatHex(sha.digest());
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e); // todo Java lo trae
        }
    }

    /**
     * Un portable se descomprime junto a la carpeta actual (mismo disco: después solo se cambia de nombre).
     *
     * @return la carpeta nueva, ya completa
     */
    private Path descomprimir(VersionDisponible v, Path paquete) throws IOException {
        Path temporal = instalacion.raiz().resolveSibling("okzo-actualizacion-" + v.version());
        borrar(temporal); // de un intento anterior
        Files.createDirectory(temporal);
        if (instalacion.paquete() == Paquete.WINDOWS_PORTABLE) {
            descomprimirZip(paquete, temporal);
        } else {
            Process tar = new ProcessBuilder("tar", "-xzf", paquete.toString(), "-C", temporal.toString())
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            try {
                if (tar.waitFor() != 0) {
                    throw new IOException("tar terminó con código " + tar.exitValue());
                }
            } catch (InterruptedException e) {
                tar.destroy();
                Thread.currentThread().interrupt();
                throw new IOException("Se interrumpió al descomprimir", e);
            }
        }
        try (Stream<Path> dentro = Files.list(temporal)) {
            Path nueva = dentro.findFirst().orElseThrow(() -> new IOException("El paquete está vacío"));
            Path programa = nueva.resolve(instalacion.raiz().relativize(instalacion.ejecutable()).toString());
            if (!Files.isRegularFile(programa)) {
                throw new IOException("Al paquete le falta su programa");
            }
            return nueva;
        }
    }

    private static void descomprimirZip(Path zip, Path destino) throws IOException {
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {
            for (ZipEntry e = in.getNextEntry(); e != null; e = in.getNextEntry()) {
                Path archivo = destino.resolve(e.getName().replace('\\', '/')).normalize();
                if (!archivo.startsWith(destino)) {
                    throw new IOException("Ruta fuera de la carpeta: " + e.getName());
                }
                if (e.isDirectory() || e.getName().endsWith("\\")) {
                    Files.createDirectories(archivo);
                } else {
                    Files.createDirectories(archivo.getParent());
                    Files.copy(in, archivo);
                }
            }
        }
    }

    /** Borra una carpeta que creó OKZO (sin seguir enlaces). */
    private static void borrar(Path raiz) throws IOException {
        if (!Files.exists(raiz, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        Files.walkFileTree(raiz, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path archivo, BasicFileAttributes a) throws IOException {
                Files.delete(archivo);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path carpeta, IOException e) throws IOException {
                if (e != null) {
                    throw e;
                }
                Files.delete(carpeta);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    // ---------- Instalar ----------

    /**
     * Lista para instalarse.
     *
     * @param nueva la carpeta nueva, ya descomprimida; null si no es portable
     */
    public record Preparada(VersionDisponible version, Path paquete, Path nueva) {
    }

    /**
     * Deja corriendo el ayudante, que espera a que OKZO se cierre. Quien llama debe cerrar OKZO en seguida; si no se
     * cierra en dos minutos, el ayudante termina sin instalar nada.
     */
    public void instalarAlCerrar(Preparada p) throws IOException {
        Files.writeString(enCurso(), "desde=" + instalacion.version() + "\na=" + p.version().version() + "\n");
        try {
            Ayudante.lanzar(instalacion, p, carpeta, registro());
        } catch (IOException e) {
            Files.deleteIfExists(enCurso());
            throw e;
        }
        anotar("Se instala la " + p.version().version() + " (" + instalacion.paquete().clave() + ", tenía la "
                + instalacion.version() + ")");
    }

    /** Cómo terminó una actualización. @param instalada false = quedó la versión que había */
    public record Resultado(Version version, boolean instalada) {
    }

    /**
     * Al abrir OKZO: si venía de una actualización, dice cómo terminó (una sola vez) y borra lo que se descargó. Si
     * falló, la descarga se conserva para el siguiente intento.
     */
    public Optional<Resultado> alArrancar() throws IOException {
        if (!Files.isRegularFile(enCurso())) {
            return Optional.empty();
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(enCurso())) {
            p.load(in);
        }
        Files.delete(enCurso());
        Optional<Version> esperada = Version.leer(p.getProperty("a"));
        if (esperada.isEmpty()) {
            return Optional.empty();
        }
        boolean instalada = instalacion.version().compareTo(esperada.get()) >= 0;
        anotar(instalada ? "Actualizada de la " + p.getProperty("desde") + " a la " + instalacion.version()
                : "No se completó la actualización a la " + esperada.get() + "; sigue la " + instalacion.version());
        if (instalada) {
            try (Stream<Path> archivos = Files.list(carpeta)) {
                for (Path a : archivos.filter(Files::isRegularFile).filter(a -> !a.equals(registro())).toList()) {
                    Files.deleteIfExists(a);
                }
            } catch (IOException e) {
                e.printStackTrace(); // solo ocupa espacio: se vuelve a intentar en la siguiente actualización
            }
        }
        return Optional.of(new Resultado(esperada.get(), instalada));
    }

    private Path enCurso() {
        return carpeta.resolve("en-curso");
    }

    private Path registro() {
        return carpeta.resolve("actualizaciones.log");
    }

    private void anotar(String texto) throws IOException {
        Files.writeString(registro(), LocalDateTime.now().withNano(0) + " " + texto + System.lineSeparator(),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }
}
