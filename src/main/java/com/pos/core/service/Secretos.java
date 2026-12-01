package com.pos.core.service;

import java.nio.charset.StandardCharsets;
import org.mindrot.jbcrypt.BCrypt;

/** Reglas y hash de PIN (cajeros) y contraseñas (jefe). */
public final class Secretos {

    public static final int LONGITUD_PIN = 4;
    public static final int MIN_CONTRASENA = 8;

    /**
     * BCrypt solo usa los primeros 72 bytes: lo que pase de ahí se ignoraría en silencio.
     * Por eso se rechaza al crear una contraseña (una letra con acento ocupa 2 bytes).
     */
    public static final int MAX_BYTES_CONTRASENA = 72;

    /** Costo de BCrypt: 2^10 rondas, seguro y aún instantáneo para el usuario. */
    private static final int COSTO_BCRYPT = 10;

    private Secretos() {
    }

    /** true si el texto tiene exactamente 4 dígitos. */
    public static boolean esPinBienFormado(String pin) {
        return pin != null && pin.matches("\\d{" + LONGITUD_PIN + "}");
    }

    public static void validarPin(String pin) {
        if (!esPinBienFormado(pin)) {
            throw new ValidacionException("El PIN debe tener exactamente " + LONGITUD_PIN + " dígitos.");
        }
    }

    public static void validarContrasena(String contrasena, String confirmacion) {
        if (contrasena == null || contrasena.isBlank()) {
            throw new ValidacionException("La contraseña no puede quedar en blanco.");
        }
        if (contrasena.length() < MIN_CONTRASENA) {
            throw new ValidacionException("La contraseña debe tener al menos " + MIN_CONTRASENA + " caracteres.");
        }
        if (bytes(contrasena) > MAX_BYTES_CONTRASENA) {
            throw new ValidacionException("La contraseña es demasiado larga: usa máximo "
                    + MAX_BYTES_CONTRASENA + " caracteres (las letras con acento cuentan doble).");
        }
        if (!contrasena.equals(confirmacion)) {
            throw new ValidacionException("Las contraseñas no coinciden.");
        }
    }

    public static String hashear(String secreto) {
        return BCrypt.hashpw(secreto, BCrypt.gensalt(COSTO_BCRYPT));
    }

    /**
     * Compara en tiempo constante; un hash dañado cuenta como "no coincide".
     *
     * <p>El límite de 72 bytes se aplica al <b>crear</b> la contraseña, no aquí: una contraseña
     * larga registrada antes de existir el límite debe seguir funcionando (rechazarla al
     * verificar dejaría fuera al jefe y no aporta seguridad).
     */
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

    private static int bytes(String texto) {
        return texto.getBytes(StandardCharsets.UTF_8).length;
    }
}
