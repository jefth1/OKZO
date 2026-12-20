package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.Inventario.Proveedor;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Implementación SQLite de {@link ProveedorDAO}. */
public class ProveedorDAOSQLite implements ProveedorDAO {

    private static final String COLUMNAS = "id, nombre, telefono, notas, activo, dias_visita";

    private final ConexionBD bd;

    public ProveedorDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @Override
    public List<Proveedor> listar(boolean incluirInactivos) {
        return bd.usar(c -> {
            String sql = "SELECT " + COLUMNAS + " FROM proveedores"
                    + (incluirInactivos ? "" : " WHERE activo = 1") + " ORDER BY nombre COLLATE NOCASE";
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
                List<Proveedor> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(mapear(rs));
                }
                return lista;
            }
        });
    }

    @Override
    public Optional<Proveedor> buscarPorId(long id) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT " + COLUMNAS + " FROM proveedores WHERE id = ?")) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
                }
            }
        });
    }

    private static Proveedor mapear(ResultSet rs) throws SQLException {
        return new Proveedor(rs.getLong("id"), rs.getString("nombre"), rs.getString("telefono"),
                rs.getString("notas"), rs.getInt("activo") == 1, rs.getInt("dias_visita"));
    }
}
