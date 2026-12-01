package com.pos.core.service;

import com.pos.core.dao.UsuarioDAO;
import com.pos.core.model.Usuario;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Autenticación con PIN o contraseña.
 *
 * <p>Protección contra adivinar PINs: tras {@value #MAX_INTENTOS} intentos fallidos
 * seguidos, el usuario queda bloqueado {@link #BLOQUEO}. Un PIN de 4 dígitos tiene solo
 * 10,000 combinaciones, así que este freno es indispensable.
 */
public class AuthService {

    public static final int MAX_INTENTOS = 5;
    public static final Duration BLOQUEO = Duration.ofSeconds(30);

    private final UsuarioDAO usuarios;
    private final Clock reloj;
    /** Fallos por usuario. Vive en memoria: una sola caja, no hace falta persistirlo. */
    private final Map<Integer, Intentos> fallos = new HashMap<>();

    public AuthService(UsuarioDAO usuarios, Clock reloj) {
        this.usuarios = usuarios;
        this.reloj = reloj;
    }

    /**
     * Verifica el PIN o la contraseña del usuario elegido en el login.
     *
     * @return el usuario autenticado
     * @throws ValidacionException con un mensaje listo para mostrar
     */
    public Usuario autenticar(int usuarioId, String secreto) {
        Usuario usuario = usuarios.buscarPorId(usuarioId)
                .filter(Usuario::activo)
                .orElseThrow(() -> new ValidacionException("Este usuario no está disponible."));

        Instant ahora = reloj.instant();
        Intentos registro = fallos.computeIfAbsent(usuarioId, id -> new Intentos());
        if (registro.bloqueadoHasta != null && ahora.isBefore(registro.bloqueadoHasta)) {
            long segundos = Duration.between(ahora, registro.bloqueadoHasta).toSeconds() + 1;
            throw new ValidacionException("Demasiados intentos. Espera " + segundos + " segundos.");
        }

        String hash = usuarios.obtenerHashSecreto(usuarioId).orElse(null);
        if (Secretos.coincide(secreto, hash)) {
            fallos.remove(usuarioId);
            return usuario;
        }

        registro.contador++;
        if (registro.contador >= MAX_INTENTOS) {
            registro.contador = 0;
            registro.bloqueadoHasta = ahora.plus(BLOQUEO);
            throw new ValidacionException("Demasiados intentos. Espera " + BLOQUEO.toSeconds() + " segundos.");
        }
        throw new ValidacionException(usuario.esJefe() ? "Contraseña incorrecta." : "PIN incorrecto.");
    }

    /** Fallos consecutivos y fin del bloqueo de un usuario. */
    private static final class Intentos {
        int contador;
        Instant bloqueadoHasta;
    }
}
