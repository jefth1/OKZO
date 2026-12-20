package com.pos.core.actualizacion;

import java.util.Arrays;
import java.util.Optional;

/**
 * Con qué paquete se instaló OKZO en esta computadora: cada uno se actualiza a su manera. Lo dice el propio paquete
 * ({@code -Dokzo.paquete}, lo ponen los scripts de {@code empaquetado/}); al correrlo con Maven no hay ninguno.
 */
public enum Paquete {

    WINDOWS_INSTALADOR("windows-instalador"), WINDOWS_PORTABLE("windows-portable"),
    LINUX_DEB("linux-deb"), LINUX_PORTABLE("linux-portable");

    private final String clave;

    Paquete(String clave) {
        this.clave = clave;
    }

    /** Su nombre en el manifiesto de cada versión. */
    public String clave() {
        return clave;
    }

    /** Una carpeta que se descomprime y ya: se actualiza cambiando la carpeta. */
    public boolean portable() {
        return this == WINDOWS_PORTABLE || this == LINUX_PORTABLE;
    }

    public boolean windows() {
        return this == WINDOWS_INSTALADOR || this == WINDOWS_PORTABLE;
    }

    static Optional<Paquete> de(String clave) {
        return Arrays.stream(values()).filter(p -> p.clave.equals(clave)).findFirst();
    }
}
