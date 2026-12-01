package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.Inventario.Categoria;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Implementación SQLite de {@link CategoriaDAO}. */
public class CategoriaDAOSQLite implements CategoriaDAO {

    private final ConexionBD bd;

    public CategoriaDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @Override
    public List<Categoria> listar(boolean incluirInactivas) {
        return bd.usar(c -> {
            String sql = "SELECT id, nombre, activa FROM categorias"
                    + (incluirInactivas ? "" : " WHERE activa = 1") + " ORDER BY nombre COLLATE NOCASE";
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
                List<Categoria> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(mapear(rs));
                }
                return lista;
            }
        });
    }

    @Override
    public Optional<Categoria> buscarPorId(long id) {
        return uno("SELECT id, nombre, activa FROM categorias WHERE id = ?", ps -> ps.setLong(1, id));
    }

    @Override
    public Optional<Categoria> buscarPorNombre(String nombre) {
        // Se compara en Java: el NOCASE de SQLite solo ignora mayúsculas en ASCII, y "LÁCTEOS" contaría como
        // distinta de "Lácteos". Las categorías son pocas, así que leerlas todas no pesa.
        return listar(true).stream().filter(c -> c.nombre().equalsIgnoreCase(nombre)).findFirst();
    }

    @Override
    public long insertar(String nombre) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO categorias (nombre) VALUES (?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, nombre);
                ps.executeUpdate();
                try (ResultSet llaves = ps.getGeneratedKeys()) {
                    llaves.next();
                    return llaves.getLong(1);
                }
            }
        });
    }

    @Override
    public void actualizar(long id, String nombre, boolean activa) {
        bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE categorias SET nombre = ?, activa = ? WHERE id = ?")) {
                ps.setString(1, nombre);
                ps.setInt(2, activa ? 1 : 0);
                ps.setLong(3, id);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Categoría inexistente: " + id);
                }
                return null;
            }
        });
    }

    @Override
    public int contarProductosActivos(long id) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT COUNT(*) FROM productos WHERE categoria_id = ? AND activo = 1")) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getInt(1);
                }
            }
        });
    }

    private Optional<Categoria> uno(String sql, Parametros parametros) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                parametros.poner(ps);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
                }
            }
        });
    }

    private static Categoria mapear(ResultSet rs) throws SQLException {
        return new Categoria(rs.getLong("id"), rs.getString("nombre"), rs.getInt("activa") == 1);
    }

    @FunctionalInterface
    private interface Parametros {
        void poner(PreparedStatement ps) throws SQLException;
    }
}
