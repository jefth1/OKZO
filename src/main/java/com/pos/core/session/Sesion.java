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
/* Campos volatile: los trabajos en segundo plano (exportar, importar) leen la sesión desde otro hilo. */
public final class Sesion {

    private static volatile Usuario usuario;
    /** Identificador de este inicio de sesión: cambia cada vez, aunque entre el mismo usuario. */
    private static volatile String id;
    private static volatile Apariencia apariencia;
    private static volatile boolean aparienciaGuardada;
    /** Versión de sesión del usuario al entrar; si el jefe lo desactiva o reactiva, deja de coincidir. */
    private static volatile Integer versionSesion;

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
    public static void iniciar(Usuario u, Apariencia guardada, Integer version) {
        versionSesion = version;
        usuario = Objects.requireNonNull(u);
        id = UUID.randomUUID().toString();
        aparienciaGuardada = guardada != null;
        apariencia = guardada != null ? guardada : Apariencia.PREDETERMINADA;
    }

    public static void cerrar() {
        versionSesion = null;
        usuario = null;
        id = null;
        apariencia = null;
        aparienciaGuardada = false;
    }

    /** Versión de sesión con la que se entró, o null si la sesión no la registró. */
    public static Integer versionSesion() {
        return versionSesion;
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
