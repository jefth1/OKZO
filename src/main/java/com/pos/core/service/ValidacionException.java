package com.pos.core.service;

/**
 * Regla de negocio no cumplida (PIN inválido, nombre repetido, credencial incorrecta…).
 * Su mensaje está pensado para mostrarse tal cual al usuario.
 */
public class ValidacionException extends RuntimeException {

    public ValidacionException(String mensaje) {
        super(mensaje);
    }
}
