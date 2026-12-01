package com.pos.core.service;

import com.pos.core.dao.UsuarioDAO;
import com.pos.core.model.Rol;
import com.pos.core.model.Usuario;
import java.util.List;

/** Alta y consulta de usuarios con sus reglas de negocio. */
public class UsuarioService {

    public static final int MAX_NOMBRE = 40;

    private final UsuarioDAO usuarios;

    public UsuarioService(UsuarioDAO usuarios) {
        this.usuarios = usuarios;
    }

    public List<Usuario> listarActivos() {
        return usuarios.listarActivos();
    }

    /** Registra un cajero que entrará con PIN. */
    public int crearCajero(String nombre, String pin) {
        String limpio = validarNombreNuevo(nombre);
        Secretos.validarPin(pin);
        return usuarios.insertar(limpio, Rol.TRABAJADOR, Secretos.hashear(pin));
    }

    /** Registra al jefe, que entrará con la contraseña que él eligió. */
    public int crearJefe(String nombre, String contrasena, String confirmacion) {
        String limpio = validarNombreNuevo(nombre);
        Secretos.validarContrasena(contrasena, confirmacion);
        return usuarios.insertar(limpio, Rol.ADMINISTRADOR, Secretos.hashear(contrasena));
    }

    /** Valida forma del nombre (sin consultar la BD). Devuelve el nombre sin espacios sobrantes. */
    public static String validarNombre(String nombre) {
        String limpio = nombre == null ? "" : nombre.trim().replaceAll("\\s+", " ");
        if (limpio.isEmpty()) {
            throw new ValidacionException("Escribe un nombre.");
        }
        if (limpio.length() > MAX_NOMBRE) {
            throw new ValidacionException("El nombre no puede pasar de " + MAX_NOMBRE + " caracteres.");
        }
        return limpio;
    }

    private String validarNombreNuevo(String nombre) {
        String limpio = validarNombre(nombre);
        if (usuarios.existeNombre(limpio)) {
            throw new ValidacionException("Ya existe un usuario llamado \"" + limpio + "\".");
        }
        return limpio;
    }
}
