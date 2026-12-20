package com.pos.core.actualizacion;

import java.util.Comparator;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Número de versión de OKZO («1.1.0»). Se compara por número: la 1.10.0 es más nueva que la 1.9.0. */
public record Version(int mayor, int menor, int parche) implements Comparable<Version> {

    private static final Pattern FORMA = Pattern.compile("v?(\\d{1,4})\\.(\\d{1,4})\\.(\\d{1,5})");

    /** Vacío si el texto no es una versión: nunca se ofrece algo que no se entiende. */
    public static Optional<Version> leer(String texto) {
        Matcher m = FORMA.matcher(texto == null ? "" : texto.trim());
        return m.matches() ? Optional.of(new Version(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
                Integer.parseInt(m.group(3)))) : Optional.empty();
    }

    @Override
    public int compareTo(Version otra) {
        return Comparator.comparingInt(Version::mayor).thenComparingInt(Version::menor).thenComparingInt(Version::parche)
                .compare(this, otra);
    }

    @Override
    public String toString() {
        return mayor + "." + menor + "." + parche;
    }
}
