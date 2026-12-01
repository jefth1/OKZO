package com.pos.core.dao;

import com.pos.core.model.Rol;
import com.pos.core.model.Usuario;
import java.util.List;
import java.util.Optional;

/**
 * Acceso a los usuarios. Es una interfaz para poder cambiar SQLite por un servidor
 * (MySQL/PostgreSQL) escribiendo otra implementación, sin tocar servicios ni pantallas.
 */
public interface UsuarioDAO {

    /** Usuarios activos para el login: primero los cajeros por nombre, el jefe al final. */
    List<Usuario> listarActivos();

    Optional<Usuario> buscarPorId(int id);

    /** Hash BCrypt del PIN o contraseña. Solo lo usa la autenticación. */
    Optional<String> obtenerHashSecreto(int id);

    /** @return id generado */
    int insertar(String nombre, Rol rol, String hashSecreto);

    boolean existeNombre(String nombre);

    boolean existeAdministrador();
}
