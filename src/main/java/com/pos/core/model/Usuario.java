package com.pos.core.model;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Usuario del sistema.
 *
 * <p>No incluye el hash de su PIN o contraseña a propósito: ese dato solo lo lee el
 * servicio de autenticación, así nunca viaja por la interfaz ni queda en la sesión.
 */
public record Usuario(int id, String nombre, Rol rol, boolean activo) {

    public boolean esJefe() {
        return rol == Rol.ADMINISTRADOR;
    }

    /** Iniciales para el avatar de la tarjeta de login: "Ana López" → "AL". */
    public String iniciales() {
        return Arrays.stream(nombre.trim().split("\\s+"))
                .limit(2)
                .map(p -> p.substring(0, 1).toUpperCase())
                .collect(Collectors.joining());
    }
}
