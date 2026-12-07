package com.pos.core.session;

import com.pos.core.model.Usuario;
import com.pos.core.tema.Apariencia;
import java.util.Objects;
import java.util.UUID;

/**
 * Usuario que está trabajando en la caja y su apariencia.
 * Hay una sola caja, así que basta con un estado global sencillo.
 *
 * <p>La cambia el hilo de JavaFX (entrar y salir). Los trabajos en segundo plano (exportar, importar) la
 * leen: por eso sus campos son {@code volatile}, y {@link #siSigueVigente} hace un paso final (publicar un
 * archivo) sin que la sesión pueda cerrarse a la mitad.
 */
public final class Sesion {

    private static volatile Usuario usuario;
    /** Identificador de este inicio de sesión: cambia cada vez, aunque entre el mismo usuario. */
    private static volatile String id;
    private static volatile Apariencia apariencia;
    private static volatile boolean aparienciaGuardada;
    /** Versión de sesión del usuario al entrar; si el jefe lo desactiva o reactiva, deja de coincidir. */
    private static volatile Integer versionSesion;
    /** Usuario, id y versión de la misma sesión, publicados juntos (null = sin sesión). */
    private static volatile Vigente vigente;

    /**
     * Usuario, identificador y versión de un mismo inicio de sesión, leídos de una vez: nunca mezclados con los de
     * otra sesión ni a medias con un cierre que ocurre en otro hilo.
     */
    public record Vigente(Usuario usuario, String id, Integer version) {
    }

    private Sesion() {
    }

    /**
     * @param guardada apariencia del usuario, o null si nunca la ha configurado
     */
    public static void iniciar(Usuario u, Apariencia guardada) {
        iniciar(u, guardada, null);
    }

    /**
     * Inicio de sesión real (desde el login), con la versión de sesión del usuario en ese momento.
     * {@code Permisos} la compara en cada operación. Sin versión (null) no se compara: solo lo usan las
     * pruebas que arman una sesión directamente.
     */
    public static synchronized void iniciar(Usuario u, Apariencia guardada, Integer version) {
        versionSesion = version;
        usuario = Objects.requireNonNull(u);
        id = UUID.randomUUID().toString();
        aparienciaGuardada = guardada != null;
        apariencia = guardada != null ? guardada : Apariencia.PREDETERMINADA;
        vigente = new Vigente(usuario, id, version);
    }

    public static synchronized void cerrar() {
        vigente = null; // primero: desde aquí nadie la ve abierta
        versionSesion = null;
        usuario = null;
        id = null;
        apariencia = null;
        aparienciaGuardada = false;
    }

    /** Un paso que no se puede interrumpir a la mitad (lanza lo que lance). */
    @FunctionalInterface
    public interface Paso {
        void hacer() throws java.io.IOException;
    }

    /**
     * Hace {@code paso} solo si la sesión vigente sigue siendo {@code sesionId}, sin que pueda cerrarse ni
     * cambiar mientras tanto (cerrar sesión espera a que termine: es un instante).
     *
     * @return false si esa sesión ya no está (no se hizo nada)
     */
    public static synchronized boolean siSigueVigente(String sesionId, Paso paso) throws java.io.IOException {
        if (sesionId == null || !sesionId.equals(id)) {
            return false;
        }
        paso.hacer();
        return true;
    }

    /** Versión de sesión con la que se entró, o null si la sesión no la registró. */
    public static Integer versionSesion() {
        return versionSesion;
    }

    /** La sesión abierta (usuario, id y versión juntos), si hay una. Sin candado: es una sola lectura. */
    public static java.util.Optional<Vigente> vigente() {
        return java.util.Optional.ofNullable(vigente);
    }

    public static boolean activa() {
        return usuario != null;
    }

    public static Usuario usuario() {
        if (usuario == null) {
            throw new IllegalStateException("No hay una sesión iniciada.");
        }
        return usuario;
    }

    /** Identificador del inicio de sesión actual, o null si no hay sesión. */
    public static String id() {
        return id;
    }

    public static Apariencia apariencia() {
        return apariencia != null ? apariencia : Apariencia.PREDETERMINADA;
    }

    /** true si el usuario aún no ha elegido su apariencia (primera vez que entra). */
    public static boolean requiereAsistente() {
        return activa() && !aparienciaGuardada;
    }

    public static void actualizarApariencia(Apariencia nueva) {
        apariencia = Objects.requireNonNull(nueva);
        aparienciaGuardada = true;
    }
}
