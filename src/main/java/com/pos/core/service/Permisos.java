package com.pos.core.service;

import com.pos.core.dao.UsuarioDAO;
import com.pos.core.model.Usuario;
import com.pos.core.session.Sesion;

/**
 * Verificación de roles en la capa de servicio.
 *
 * <p>Las pantallas ya esconden lo que un cajero no debe ver, pero la regla se valida aquí
 * también. El actor <b>siempre</b> sale de la sesión iniciada (nunca de un parámetro que
 * pudiera venir alterado) y se relee de la base de datos, porque pudo haber sido desactivado.
 * Llamar dentro de la transacción de la operación para que la comprobación y la escritura
 * vean el mismo estado.
 */
public class Permisos {

    private final UsuarioDAO usuarios;

    public Permisos(UsuarioDAO usuarios) {
        this.usuarios = usuarios;
    }

    /**
     * @return el usuario de la sesión (cajero o jefe), leído de nuevo desde la base de datos
     * @throws ValidacionException si no hay sesión o el usuario ya no está activo
     */
    public Usuario exigirUsuario() {
        if (!Sesion.activa()) {
            throw new ValidacionException("Inicia sesión para hacer esto.");
        }
        Usuario u = usuarios.buscarPorId(Sesion.usuario().id())
                .filter(Usuario::activo)
                .orElseThrow(() -> new ValidacionException("Tu usuario ya no está activo. Avisa al jefe."));
        exigirSesionVigente(u);
        return u;
    }

    /**
     * Comprueba que el jefe de una autorización siga activo (pudo desactivarse después de autorizar).
     *
     * @throws ValidacionException si ya no es un jefe activo
     */
    public Usuario exigirJefeActivo(int jefeId) {
        return usuarios.buscarPorId(jefeId)
                .filter(Usuario::activo)
                .filter(Usuario::esJefe)
                .orElseThrow(() -> new ValidacionException("La autorización ya no es válida. Pide de nuevo la contraseña del jefe."));
    }

    /**
     * @return el jefe de la sesión, leído de nuevo desde la base de datos
     * @throws ValidacionException si no hay sesión o quien la inició no es un jefe activo
     */
    public Usuario exigirJefe() {
        if (!Sesion.activa()) {
            throw new ValidacionException("Inicia sesión como jefe para hacer esto.");
        }
        Usuario u = usuarios.buscarPorId(Sesion.usuario().id())
                .filter(Usuario::activo)
                .filter(Usuario::esJefe)
                .orElseThrow(() -> new ValidacionException("Solo el jefe puede hacer esto."));
        exigirSesionVigente(u);
        return u;
    }

    /**
     * Usuario de la sesión aunque ya no esté activo: solo para conservar la venta en pantalla al cerrar
     * sesión (pausarla), para que una baja no la pierda ni deje a Caja sin salida.
     */
    Usuario usuarioParaSalir() {
        if (!Sesion.activa()) {
            throw new ValidacionException("Inicia sesión para hacer esto.");
        }
        return usuarios.buscarPorId(Sesion.usuario().id())
                .orElseThrow(() -> new ValidacionException("Tu usuario ya no existe."));
    }

    /** Sesión que pidió el trabajo que corre en este hilo (segundo plano); null = la actual. */
    private static final ThreadLocal<String> SESION_DEL_TRABAJO = new ThreadLocal<>();

    /**
     * Corre {@code trabajo} ligado al inicio de sesión que lo pidió: si mientras tanto se cerró esa sesión (o
     * entró otra persona), toda comprobación de permisos falla y no se guarda nada a nombre de otro.
     */
    public static <T> T enSesion(String sesionId, java.util.function.Supplier<T> trabajo) {
        SESION_DEL_TRABAJO.set(sesionId);
        try {
            return trabajo.get();
        } finally {
            SESION_DEL_TRABAJO.remove();
        }
    }

    /** La sesión a la que está ligado el trabajo de este hilo, o la vigente si no hay ninguna. */
    public static String sesionDelTrabajo() {
        String s = SESION_DEL_TRABAJO.get();
        return s != null ? s : Sesion.id();
    }

    /** Si el jefe desactivó o reactivó al usuario desde que entró, esta sesión ya no vale. */
    private void exigirSesionVigente(Usuario u) {
        String delTrabajo = SESION_DEL_TRABAJO.get();
        if (delTrabajo != null && !delTrabajo.equals(Sesion.id())) {
            throw new ValidacionException("Se cerró la sesión que pidió esto mientras se hacía: no se guardó nada.");
        }
        Integer version = Sesion.versionSesion();
        if (version != null && version != usuarios.versionSesion(u.id())) {
            throw new ValidacionException("Tu sesión ya no es válida (el jefe cambió tu acceso). Vuelve a iniciar sesión.");
        }
    }
}
