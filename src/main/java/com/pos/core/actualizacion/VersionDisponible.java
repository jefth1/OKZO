package com.pos.core.actualizacion;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

/**
 * Una versión publicada, según su manifiesto ({@code okzo-actualizacion.properties}, lo genera
 * {@code empaquetado/manifiesto.sh} al publicar).
 *
 * @param archivo   el paquete que le toca a esta computadora
 * @param sha256    huella del paquete: si lo descargado no coincide, no se instala
 * @param novedades qué trae, un renglón por punto
 */
public record VersionDisponible(Version version, String archivo, String sha256, long tamano, List<String> novedades) {

    private static final long MAX_TAMANO = 1L << 30; // 1 GB: algo más grande no es OKZO

    /** Vacío si el manifiesto no trae el paquete de esta computadora o algo en él no tiene sentido. */
    static Optional<VersionDisponible> leer(Properties manifiesto, Paquete paquete) {
        Optional<Version> version = Version.leer(manifiesto.getProperty("version"));
        String archivo = manifiesto.getProperty(paquete.clave(), "").trim();
        String sha = manifiesto.getProperty(paquete.clave() + ".sha256", "").trim().toLowerCase(java.util.Locale.ROOT);
        long tamano;
        try {
            tamano = Long.parseLong(manifiesto.getProperty(paquete.clave() + ".tamano", "").trim());
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        // Solo un nombre simple: con él se arma la dirección y el archivo en el disco
        if (version.isEmpty() || !archivo.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,120}") || !sha.matches("[0-9a-f]{64}")
                || tamano <= 0 || tamano > MAX_TAMANO) {
            return Optional.empty();
        }
        List<String> novedades = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            String n = manifiesto.getProperty("novedad." + i, "").trim();
            if (!n.isEmpty()) {
                novedades.add(n.length() > 200 ? n.substring(0, 200) + "…" : n);
            }
        }
        return Optional.of(new VersionDisponible(version.get(), archivo, sha, tamano, List.copyOf(novedades)));
    }
}
