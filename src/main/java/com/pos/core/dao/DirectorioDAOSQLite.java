package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.Contacto;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Implementación SQLite de {@link DirectorioDAO} sobre la tabla "proveedores" o "clientes". */
public class DirectorioDAOSQLite implements DirectorioDAO {

    private final ConexionBD bd;
    private final String tabla;
    /** Solo los proveedores tienen días de visita. */
    private final boolean conDias;
    private final String columnas;

    private DirectorioDAOSQLite(ConexionBD bd, String tabla, boolean conDias) {
        this.bd = bd;
        this.tabla = tabla;
        this.conDias = conDias;
        this.columnas = "id, nombre, telefono, notas, activo, " + (conDias ? "dias_visita" : "0 AS dias_visita");
    }

    public static DirectorioDAOSQLite proveedores(ConexionBD bd) {
        return new DirectorioDAOSQLite(bd, "proveedores", true);
    }

    public static DirectorioDAOSQLite clientes(ConexionBD bd) {
        return new DirectorioDAOSQLite(bd, "clientes", false);
    }

    @Override
    public List<Contacto> listar(boolean incluirInactivos) {
        return bd.usar(c -> {
            String sql = "SELECT " + columnas + " FROM " + tabla
                    + (incluirInactivos ? "" : " WHERE activo = 1") + " ORDER BY nombre COLLATE NOCASE";
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
                List<Contacto> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(mapear(rs));
                }
                return lista;
            }
        });
    }

    @Override
    public Optional<Contacto> buscarPorId(long id) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT " + columnas + " FROM " + tabla + " WHERE id = ?")) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public Optional<Contacto> buscarPorNombre(String nombre) {
        // En Java: el NOCASE de SQLite solo ignora mayúsculas en ASCII ("ÁGUILA" contaría distinto de "Águila")
        return listar(true).stream().filter(x -> x.nombre().equalsIgnoreCase(nombre)).findFirst();
    }

    @Override
    public long insertar(String nombre, String telefono, String notas) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO " + tabla + " (nombre, telefono, notas) VALUES (?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, nombre);
                ps.setString(2, telefono);
                ps.setString(3, notas);
                ps.executeUpdate();
                try (ResultSet llaves = ps.getGeneratedKeys()) {
                    llaves.next();
                    return llaves.getLong(1);
                }
            }
        });
    }

    @Override
    public void actualizar(long id, String nombre, String telefono, String notas, boolean activo) {
        bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE " + tabla + " SET nombre = ?, telefono = ?, notas = ?, activo = ? WHERE id = ?")) {
                ps.setString(1, nombre);
                ps.setString(2, telefono);
                ps.setString(3, notas);
                ps.setInt(4, activo ? 1 : 0);
                ps.setLong(5, id);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Registro inexistente en " + tabla + ": " + id);
                }
                return null;
            }
        });
    }

    @Override
    public void cambiarDias(long id, int dias) {
        if (!conDias) {
            throw new IllegalStateException("«" + tabla + "» no tiene días de visita");
        }
        bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE " + tabla + " SET dias_visita = ? WHERE id = ?")) {
                ps.setInt(1, dias);
                ps.setLong(2, id);
                return ps.executeUpdate();
            }
        });
    }

    private static Contacto mapear(ResultSet rs) throws SQLException {
        return new Contacto(rs.getLong("id"), rs.getString("nombre"), rs.getString("telefono"), rs.getString("notas"),
                rs.getInt("activo") == 1, rs.getInt("dias_visita"));
    }
}
