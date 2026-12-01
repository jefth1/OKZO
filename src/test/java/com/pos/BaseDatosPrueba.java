package com.pos;

import com.pos.core.dao.AparienciaDAOSQLite;
import com.pos.core.dao.TiendaDAOSQLite;
import com.pos.core.dao.UsuarioDAOSQLite;
import com.pos.core.db.ConexionBD;
import com.pos.core.db.Migraciones;
import java.nio.file.Path;

/** Base de datos real (SQLite) en una carpeta temporal, con el esquema ya aplicado. */
public final class BaseDatosPrueba {

    public final ConexionBD bd;
    public final UsuarioDAOSQLite usuarios;
    public final TiendaDAOSQLite tienda;
    public final AparienciaDAOSQLite apariencias;

    public BaseDatosPrueba(Path carpeta) {
        bd = new ConexionBD(carpeta.resolve("prueba.db"));
        Migraciones.aplicar(bd);
        usuarios = new UsuarioDAOSQLite(bd);
        tienda = new TiendaDAOSQLite(bd);
        apariencias = new AparienciaDAOSQLite(bd);
    }
}
