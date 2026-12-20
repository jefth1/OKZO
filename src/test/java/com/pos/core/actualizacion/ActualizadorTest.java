package com.pos.core.actualizacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.core.service.ValidacionException;
import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Buscar, comprobar y descargar la versión nueva. Que se instala de verdad lo prueba empaquetado/probar-actualizacion. */
class ActualizadorTest {

    private static final byte[] PAQUETE = "el paquete nuevo".repeat(5_000).getBytes();

    @TempDir Path dir;
    private HttpServer servidor;
    private final Map<String, byte[]> publicado = new ConcurrentHashMap<>();
    private Path programa;
    private Actualizador actualizador;

    @BeforeEach
    void preparar() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        servidor.createContext("/", e -> {
            byte[] cuerpo = publicado.get(e.getRequestURI().getPath());
            e.sendResponseHeaders(cuerpo == null ? 404 : 200, cuerpo == null ? -1 : cuerpo.length);
            if (cuerpo != null) {
                e.getResponseBody().write(cuerpo);
            }
            e.close();
        });
        servidor.start();
        programa = dir.resolve("app/OKZO/bin/OKZO");
        Files.createDirectories(programa.getParent());
        Files.createDirectories(dir.resolve("app/OKZO/lib"));
        Files.writeString(programa, "");
        actualizador = con(Paquete.LINUX_DEB, "1.1.0");
    }

    @AfterEach
    void cerrar() {
        servidor.stop(0);
    }

    private Actualizador con(Paquete paquete, String version) {
        return new Actualizador(new Instalacion(paquete, Version.leer(version).orElseThrow(), programa),
                URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/"), dir.resolve("actualizaciones"));
    }

    private void publicar(String version, String archivo, String sha, long tamano) {
        publicado.put("/latest/download/okzo-actualizacion.properties", ("version=" + version + "\nnovedad.1=Más rápido\n"
                + "linux-deb=" + archivo + "\nlinux-deb.sha256=" + sha + "\nlinux-deb.tamano=" + tamano + "\n")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String sha(byte[] datos) throws Exception {
        return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(datos));
    }

    @Test
    void soloOfreceUnaVersionMasNuevaYBienDescrita() throws Exception {
        String sha = sha(PAQUETE);
        assertThrows(java.io.IOException.class, actualizador::buscar, "La 1.0.1 publicada no trae manifiesto");
        publicar("1.10.0", "okzo_1.10.0_amd64.deb", sha, PAQUETE.length);
        VersionDisponible v = actualizador.buscar().orElseThrow();
        assertEquals("1.10.0 [Más rápido]", v.version() + " " + v.novedades());
        assertTrue(con(Paquete.LINUX_DEB, "1.9.9").buscar().isPresent(), "Se compara por número, no por letra");
        assertTrue(con(Paquete.LINUX_DEB, "1.10.0").buscar().isEmpty(), "Ya la tiene");
        assertTrue(con(Paquete.LINUX_DEB, "2.0.0").buscar().isEmpty(), "Nunca ofrece regresar a una anterior");
        assertTrue(con(Paquete.WINDOWS_INSTALADOR, "1.1.0").buscar().isEmpty(), "Esa versión no trae su paquete");

        for (String malo : List.of("../okzo.deb", "a/b.deb", "", "-o.deb", "http://otro/x.deb")) {
            publicar("1.10.0", malo, sha, PAQUETE.length);
            assertTrue(actualizador.buscar().isEmpty(), malo);
        }
        publicar("1.10.0", "okzo.deb", "abc", PAQUETE.length);
        assertTrue(actualizador.buscar().isEmpty(), "Sin huella no se puede comprobar");
        publicar("más nueva", "okzo.deb", sha, PAQUETE.length);
        assertTrue(actualizador.buscar().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> Actualizador.direccion("http://otro.lado/"), "Solo cifrado");
    }

    @Test
    void loDescargadoSeCompruebaAntesDeInstalarse() throws Exception {
        publicar("1.2.0", "okzo.deb", sha(PAQUETE), PAQUETE.length);
        VersionDisponible v = actualizador.buscar().orElseThrow();
        Path descargado = dir.resolve("actualizaciones/okzo.deb");

        assertThrows(ValidacionException.class, () -> actualizador.descargar(v, a -> { }, () -> false), "No está publicado");
        byte[] alterado = PAQUETE.clone();
        alterado[100]++;
        publicado.put("/download/v1.2.0/okzo.deb", alterado);
        assertThrows(ValidacionException.class, () -> actualizador.descargar(v, a -> { }, () -> false), "Otra huella");
        publicado.put("/download/v1.2.0/okzo.deb", java.util.Arrays.copyOf(PAQUETE, 900));
        assertThrows(ValidacionException.class, () -> actualizador.descargar(v, a -> { }, () -> false), "Incompleto");
        publicado.put("/download/v1.2.0/okzo.deb", PAQUETE);
        assertTrue(actualizador.descargar(v, a -> { }, () -> true).isEmpty(), "Cancelado");
        assertFalse(Files.exists(descargado), "Nada de eso queda como si sirviera");

        double[] avance = {0};
        assertEquals(descargado, actualizador.descargar(v, a -> avance[0] = a, () -> false).orElseThrow().paquete());
        assertEquals(1, avance[0]);
        publicado.remove("/download/v1.2.0/okzo.deb");
        assertTrue(actualizador.descargar(v, a -> { }, () -> false).isPresent(), "Ya descargada, no se vuelve a bajar");
    }

    @Test
    void unPortableConArchivosDelUsuarioNoSeReemplaza() throws Exception {
        Instalacion portable = con(Paquete.LINUX_PORTABLE, "1.1.0").instalacion();
        assertTrue(portable.sePuedeActualizar());
        Files.writeString(dir.resolve("app/OKZO/inventario de la tienda.xlsx"), "");
        assertFalse(portable.sePuedeActualizar());
    }

    @Test
    void alAbrirDiceUnaVezComoTermino() throws Exception {
        assertTrue(actualizador.alArrancar().isEmpty());
        Path carpeta = Files.createDirectories(dir.resolve("actualizaciones"));
        Files.writeString(carpeta.resolve("okzo.deb"), "descarga");
        Files.writeString(carpeta.resolve("en-curso"), "desde=1.1.0\na=1.2.0\n");
        assertEquals("1.2.0 false", como(actualizador));
        assertTrue(Files.exists(carpeta.resolve("okzo.deb")), "Falló: la descarga sirve para el siguiente intento");
        assertTrue(actualizador.alArrancar().isEmpty(), "Una sola vez");
        Files.writeString(carpeta.resolve("en-curso"), "desde=1.1.0\na=1.2.0\n");
        assertEquals("1.2.0 true", como(con(Paquete.LINUX_DEB, "1.2.0")));
        assertFalse(Files.exists(carpeta.resolve("okzo.deb")), "Instalada: la descarga ya no ocupa espacio");
    }

    private static String como(Actualizador a) throws Exception {
        Actualizador.Resultado r = a.alArrancar().orElseThrow();
        return r.version() + " " + r.instalada();
    }

    /** Lo que escribe el flujo de publicación es lo que lee OKZO (con las novedades reales de esta versión). */
    @Test
    void elManifiestoQueSePublicaSeEntiende() throws Exception {
        String version = Files.readAllLines(Path.of("empaquetado/NOVEDADES.txt")).getFirst();
        Path paquetes = Files.createDirectory(dir.resolve("paquetes"));
        for (String nombre : List.of("OKZO-" + version + "-windows-instalador.exe", "OKZO-" + version + "-windows-portable.zip",
                "okzo_" + version + "_amd64.deb", "OKZO-" + version + "-linux.tar.gz")) {
            Files.write(paquetes.resolve(nombre), PAQUETE);
        }
        Process p = new ProcessBuilder("bash", "empaquetado/manifiesto.sh", "v" + version, paquetes.toString())
                .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        assertEquals(0, p.waitFor());
        publicado.put("/latest/download/okzo-actualizacion.properties",
                Files.readAllBytes(paquetes.resolve("okzo-actualizacion.properties")));
        for (Paquete paquete : Paquete.values()) {
            VersionDisponible v = con(paquete, "1.0.0").buscar().orElseThrow();
            assertEquals(version + " " + sha(PAQUETE) + " " + PAQUETE.length, v.version() + " " + v.sha256() + " " + v.tamano());
            assertEquals(Files.readAllLines(Path.of("empaquetado/NOVEDADES.txt")).stream().skip(1).toList(), v.novedades());
        }
    }
}
