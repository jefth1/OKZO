package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.UsuarioDAO;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Evento;
import com.pos.core.model.Rol;
import com.pos.core.model.Usuario;
import java.util.List;

/** Alta y consulta de usuarios con sus reglas de negocio. */
public class UsuarioService {

    public static final int MAX_NOMBRE = 40;

    private final ConexionBD bd;
    private final UsuarioDAO usuarios;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;

    public UsuarioService(ConexionBD bd, UsuarioDAO usuarios, Permisos permisos, BitacoraDAO bitacora) {
        this.bd = bd;
        this.usuarios = usuarios;
        this.permisos = permisos;
        this.bitacora = bitacora;
    }

    public List<Usuario> listarActivos() {
        return usuarios.listarActivos();
    }

    /** El jefe (el de la sesión) registra un cajero que entrará con PIN. */
    public int crearCajero(String nombre, String pin) {
        // Permiso, alta y bitácora en la misma transacción: o se guardan todas, o ninguna
        return bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            int id = registrarCajero(nombre, pin);
            bitacora.registrar(jefe.id(), Evento.ALTA_USUARIO, "Cajero: " + validarNombre(nombre));
            return id;
        });
    }

    /** El jefe (el de la sesión) registra a otro jefe, que entrará con su contraseña. */
    public int crearJefe(String nombre, String contrasena, String confirmacion) {
        return bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            int id = registrarJefe(nombre, contrasena, confirmacion);
            bitacora.registrar(jefe.id(), Evento.ALTA_USUARIO, "Jefe: " + validarNombre(nombre));
            return id;
        });
    }

    /**
     * Alta sin sesión. Solo la usa {@link ConfiguracionService} durante la configuración inicial,
     * que ya verificó que aún no existe un jefe (por eso no es pública).
     */
    int registrarCajero(String nombre, String pin) {
        String limpio = validarNombreNuevo(nombre);
        Secretos.validarPin(pin);
        return usuarios.insertar(limpio, Rol.TRABAJADOR, Secretos.hashear(pin));
    }

    /** Igual que {@link #registrarCajero}, para el jefe. */
    int registrarJefe(String nombre, String contrasena, String confirmacion) {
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
