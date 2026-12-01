package com.pos.core.service;

import org.mindrot.jbcrypt.BCrypt;

/** Reglas y hash de PIN (cajeros) y contraseñas (jefe). */
public final class Secretos {

    public static final int LONGITUD_PIN = 4;
    public static final int MIN_CONTRASENA = 8;

    /** Costo de BCrypt: 2^10 rondas, seguro y aún instantáneo para el usuario. */
    private static final int COSTO_BCRYPT = 10;

    private Secretos() {
    }

    public static void validarPin(String pin) {
        if (pin == null || !pin.matches("\\d{" + LONGITUD_PIN + "}")) {
            throw new ValidacionException("El PIN debe tener exactamente " + LONGITUD_PIN + " dígitos.");
        }
    }

    public static void validarContrasena(String contrasena, String confirmacion) {
        if (contrasena == null || contrasena.length() < MIN_CONTRASENA) {
            throw new ValidacionException("La contraseña debe tener al menos " + MIN_CONTRASENA + " caracteres.");
        }
        if (!contrasena.equals(confirmacion)) {
            throw new ValidacionException("Las contraseñas no coinciden.");
        }
    }

    public static String hashear(String secreto) {
        return BCrypt.hashpw(secreto, BCrypt.gensalt(COSTO_BCRYPT));
    }

    /** Compara en tiempo constante; un hash dañado cuenta como "no coincide". */
    public static boolean coincide(String secreto, String hash) {
        if (secreto == null || hash == null) {
            return false;
        }
        try {
            return BCrypt.checkpw(secreto, hash);
        } catch (IllegalArgumentException hashInvalido) {
            return false;
        }
    }
}
