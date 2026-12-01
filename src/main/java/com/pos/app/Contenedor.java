package com.pos.app;

import com.pos.core.dao.AparienciaDAOSQLite;
import com.pos.core.dao.TiendaDAOSQLite;
import com.pos.core.dao.UsuarioDAOSQLite;
import com.pos.core.db.ConexionBD;
import com.pos.core.db.Migraciones;
import com.pos.core.service.AparienciaService;
import com.pos.core.service.AuthService;
import com.pos.core.service.ConfiguracionService;
import com.pos.core.service.UsuarioService;
import java.time.Clock;

/**
 * Arma las piezas de la aplicación (base de datos → DAO → servicios) en un solo lugar.
 *
 * <p>Los controladores piden aquí sus servicios. Es el único sitio que sabe que se usa
 * SQLite: para pasar a un servidor bastará con cambiar las implementaciones de DAO aquí.
 */
public final class Contenedor {

    private static AuthService auth;
    private static UsuarioService usuarios;
    private static AparienciaService apariencia;
    private static ConfiguracionService configuracion;

    private Contenedor() {
    }

    /** Aplica las migraciones pendientes y crea los servicios. Se llama una vez al arrancar. */
    public static void inicializar(ConexionBD bd) {
        Migraciones.aplicar(bd);

        UsuarioDAOSQLite usuarioDAO = new UsuarioDAOSQLite(bd);
        usuarios = new UsuarioService(usuarioDAO);
        auth = new AuthService(usuarioDAO, Clock.systemDefaultZone());
        apariencia = new AparienciaService(new AparienciaDAOSQLite(bd));
        configuracion = new ConfiguracionService(bd, new TiendaDAOSQLite(bd), usuarioDAO, usuarios);
    }

    public static AuthService auth() {
        return requerir(auth);
    }

    public static UsuarioService usuarios() {
        return requerir(usuarios);
    }

    public static AparienciaService apariencia() {
        return requerir(apariencia);
    }

    public static ConfiguracionService configuracion() {
        return requerir(configuracion);
    }

    private static <T> T requerir(T servicio) {
        if (servicio == null) {
            throw new IllegalStateException("Contenedor.inicializar() no se ha llamado.");
        }
        return servicio;
    }
}
