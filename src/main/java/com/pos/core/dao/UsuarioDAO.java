package com.pos.core.dao;

import com.pos.core.model.Rol;
import com.pos.core.model.Usuario;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Acceso a los usuarios. Es una interfaz para poder cambiar SQLite por un servidor
 * (MySQL/PostgreSQL) escribiendo otra implementación, sin tocar servicios ni pantallas.
 */
public interface UsuarioDAO {

    /** Todos los usuarios (activos y desactivados) para la sección Usuarios del jefe, por nombre. */
    List<Usuario> listarTodos();

    /**
     * Cambia el PIN o la contraseña (hash BCrypt), limpia los intentos fallidos y el bloqueo, y sube la versión de
     * sesión (las sesiones abiertas y las autorizaciones dadas con el secreto anterior dejan de valer).
     */
    void cambiarSecreto(int id, String hashSecreto);

    /** Activa o desactiva, y sube la versión de sesión (las sesiones abiertas antes dejan de valer). */
    void cambiarActivo(int id, boolean activo);

    /** Versión de sesión actual del usuario (0 si no existe). */
    int versionSesion(int id);

    /** Jefes activos (para no dejar la tienda sin ninguno). */
    int contarJefesActivos();

    /** Usuarios activos para el login: primero los cajeros por nombre, el jefe al final. */
    List<Usuario> listarActivos();

    Optional<Usuario> buscarPorId(int id);

    /** Hash BCrypt del PIN o contraseña. Solo lo usa la autenticación. */
    Optional<String> obtenerHashSecreto(int id);

    /** @return id generado */
    int insertar(String nombre, Rol rol, String hashSecreto);

    boolean existeNombre(String nombre);

    /** true si hay algún jefe registrado, aunque esté desactivado. */
    boolean existeAdministradorRegistrado();

    /** Jefes activos: se usan para autorizar operaciones delicadas con contraseña. */
    List<Usuario> listarJefesActivos();

    /** Intentos fallidos y fin del bloqueo del usuario (persisten entre reinicios). */
    EstadoAcceso obtenerEstadoAcceso(int id);

    void guardarEstadoAcceso(int id, EstadoAcceso estado);

    /**
     * @param intentos       fallos consecutivos desde el último acceso correcto
     * @param bloqueadoHasta fin del bloqueo, o null si no está bloqueado
     */
    record EstadoAcceso(int intentos, Instant bloqueadoHasta) {

        public static final EstadoAcceso LIMPIO = new EstadoAcceso(0, null);
    }
}
