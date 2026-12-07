package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Optional;

/** Implementación SQLite de {@link TiendaDAO}. La tienda es siempre la fila con id = 1. */
public class TiendaDAOSQLite implements TiendaDAO {

    private final ConexionBD bd;

    public TiendaDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @Override
    public Optional<String> obtenerNombre() {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT nombre FROM tienda WHERE id = 1");
                 ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getString(1)) : Optional.empty();
            }
        });
    }

    @Override
    public boolean revisarPermisos() {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT revisar_permisos FROM tienda WHERE id = 1");
                 ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) == 1;
            }
        });
    }

    @Override
    public void permisosRevisados() {
        bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE tienda SET revisar_permisos = 0 WHERE id = 1")) {
                return ps.executeUpdate();
            }
        });
    }

    @Override
    public void guardarNombre(String nombre) {
        bd.usar(c -> {
            String sql = "INSERT INTO tienda (id, nombre) VALUES (1, ?) "
                    + "ON CONFLICT (id) DO UPDATE SET nombre = excluded.nombre";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, nombre);
                return ps.executeUpdate();
            }
        });
    }
}
