package com.pos.core.session;

import com.pos.core.model.Usuario;
import com.pos.core.tema.Apariencia;
import java.util.Objects;
import java.util.UUID;

/**
 * Usuario que está trabajando en la caja y su apariencia.
 * Hay una sola caja, así que basta con un estado global sencillo.
 *
 * <p><b>Solo se usa desde el hilo de JavaFX</b> (no está sincronizada). Si un módulo hace trabajo
 * en segundo plano (p. ej. exportar a Excel), debe tomar los datos de la sesión antes de lanzarlo.
 */
public final class Sesion {

    private static Usuario usuario;
    /** Identificador de este inicio de sesión: cambia cada vez, aunque entre el mismo usuario. */
    private static String id;
    private static Apariencia apariencia;
    private static boolean aparienciaGuardada;

    private Sesion() {
    }

    /**
     * @param guardada apariencia del usuario, o null si nunca la ha configurado
     */
    public static void iniciar(Usuario u, Apariencia guardada) {
        usuario = Objects.requireNonNull(u);
        id = UUID.randomUUID().toString();
        aparienciaGuardada = guardada != null;
        apariencia = guardada != null ? guardada : Apariencia.PREDETERMINADA;
    }

    public static void cerrar() {
        usuario = null;
        id = null;
        apariencia = null;
        aparienciaGuardada = false;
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
