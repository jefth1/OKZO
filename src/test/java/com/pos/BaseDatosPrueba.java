package com.pos;

import com.pos.core.dao.AparienciaDAOSQLite;
import com.pos.core.dao.BitacoraDAOSQLite;
import com.pos.core.dao.TiendaDAOSQLite;
import com.pos.core.dao.UsuarioDAOSQLite;
import com.pos.core.db.ConexionBD;
import com.pos.core.db.Migraciones;
import com.pos.core.model.Rol;
import com.pos.core.model.Usuario;
import com.pos.core.service.Permisos;
import com.pos.core.service.Secretos;
import com.pos.core.service.UsuarioService;
import java.nio.file.Path;

/** Base de datos real (SQLite) en una carpeta temporal, con el esquema ya aplicado. */
public final class BaseDatosPrueba {

    public final ConexionBD bd;
    public final UsuarioDAOSQLite usuarios;
    public final TiendaDAOSQLite tienda;
    public final AparienciaDAOSQLite apariencias;
    public final BitacoraDAOSQLite bitacora;
    public final Permisos permisos;
    public final com.pos.core.dao.PermisoDAOSQLite permisosConcedidos;
    public final UsuarioService usuarioService;

    public BaseDatosPrueba(Path carpeta) {
        bd = new ConexionBD(carpeta.resolve("prueba.db"));
        Migraciones.aplicar(bd);
        // Como una tienda que ya pasó la configuración inicial: el horario de alcohol está confirmado
        bd.usar(c -> c.createStatement().executeUpdate("UPDATE regla_alcohol SET confirmada = 1"));
        usuarios = new UsuarioDAOSQLite(bd);
        tienda = new TiendaDAOSQLite(bd);
        apariencias = new AparienciaDAOSQLite(bd);
        bitacora = new BitacoraDAOSQLite(bd);
        permisosConcedidos = new com.pos.core.dao.PermisoDAOSQLite(bd);
        permisos = new Permisos(usuarios, permisosConcedidos);
        usuarioService = new UsuarioService(bd, usuarios, permisos, bitacora, permisosConcedidos);
    }

    /** Inserta un cajero directo en la BD (atajo de pruebas, sin pasar por permisos). */
    public Usuario cajero(String nombre, String pin) {
        int id = usuarios.insertar(nombre, Rol.TRABAJADOR, Secretos.hashear(pin));
        return usuarios.buscarPorId(id).orElseThrow();
    }

    /** Inserta un jefe directo en la BD (atajo de pruebas, sin pasar por permisos). */
    public Usuario jefe(String nombre, String contrasena) {
        int id = usuarios.insertar(nombre, Rol.ADMINISTRADOR, Secretos.hashear(contrasena));
        return usuarios.buscarPorId(id).orElseThrow();
    }
}
