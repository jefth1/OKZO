package com.pos.core.actualizacion;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * El OKZO que está corriendo: qué paquete es, su versión y su programa.
 *
 * @param ejecutable el programa que abre OKZO ({@code OKZO.exe} o {@code bin/OKZO})
 */
public record Instalacion(Paquete paquete, Version version, Path ejecutable) {

    /** Lo que trae la carpeta de un portable. Si hay algo más, es del usuario y la carpeta no se reemplaza. */
    private static final Set<String> CARPETA_WINDOWS = Set.of("okzo.exe", "okzo.ico", "app", "runtime");
    private static final Set<String> CARPETA_LINUX = Set.of("bin", "lib");

    /** Vacío si no es un paquete (Maven, VS Code): ahí no hay nada que actualizar. */
    public static Optional<Instalacion> actual() {
        String programa = System.getProperty("jpackage.app-path"); // los dos los pone el lanzador de jpackage
        Optional<Version> version = Version.leer(System.getProperty("jpackage.app-version"));
        Optional<Paquete> paquete = Paquete.de(System.getProperty("okzo.paquete"));
        return programa == null || version.isEmpty() || paquete.isEmpty() ? Optional.empty()
                : Optional.of(new Instalacion(paquete.get(), version.get(), Path.of(programa).toAbsolutePath()));
    }

    /** La carpeta completa de OKZO (la que se descomprimió o donde se instaló). */
    public Path raiz() {
        return paquete.windows() ? ejecutable.getParent() : ejecutable.getParent().getParent();
    }

    /**
     * ¿OKZO puede instalar la versión nueva por su cuenta? Si no, se ofrece la página de descarga: un portable en una
     * carpeta sin permiso para escribir o con archivos del usuario dentro, o un Linux sin la ventana que pide la clave.
     */
    public boolean sePuedeActualizar() {
        if (!Files.isRegularFile(ejecutable)) {
            return false;
        }
        return switch (paquete) {
            case WINDOWS_INSTALADOR -> true;
            case LINUX_DEB -> Files.isExecutable(Path.of("/usr/bin/pkexec"));
            case WINDOWS_PORTABLE, LINUX_PORTABLE -> Files.isWritable(raiz().getParent()) && soloTieneLoDeOkzo();
        };
    }

    private boolean soloTieneLoDeOkzo() {
        Set<String> suyo = paquete.windows() ? CARPETA_WINDOWS : CARPETA_LINUX;
        try (Stream<Path> dentro = Files.list(raiz())) {
            return dentro.allMatch(p -> suyo.contains(paquete.windows()
                    ? p.getFileName().toString().toLowerCase(java.util.Locale.ROOT) : p.getFileName().toString()));
        } catch (IOException e) {
            return false;
        }
    }
}
