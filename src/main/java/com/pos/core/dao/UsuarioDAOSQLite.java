package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.Rol;
import com.pos.core.model.Usuario;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Implementación SQLite de {@link UsuarioDAO}. Todas las consultas usan parámetros (sin concatenar SQL). */
public class UsuarioDAOSQLite implements UsuarioDAO {

    private static final String COLUMNAS = "id, nombre, rol, activo";

    private final ConexionBD bd;

    public UsuarioDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @Override
    public List<Usuario> listarActivos() {
        return bd.usar(c -> {
            String sql = "SELECT " + COLUMNAS + " FROM usuarios WHERE activo = 1 "
                    + "ORDER BY rol = 'ADMINISTRADOR', nombre";
            try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                List<Usuario> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(mapear(rs));
                }
                return lista;
            }
        });
    }

    @Override
    public Optional<Usuario> buscarPorId(int id) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT " + COLUMNAS + " FROM usuarios WHERE id = ?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public Optional<String> obtenerHashSecreto(int id) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT hash_secreto FROM usuarios WHERE id = ?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(rs.getString(1)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public int insertar(String nombre, Rol rol, String hashSecreto) {
        return bd.usar(c -> {
            String sql = "INSERT INTO usuarios (nombre, rol, hash_secreto) VALUES (?, ?, ?)";
            try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, nombre);
                ps.setString(2, rol.name());
                ps.setString(3, hashSecreto);
                ps.executeUpdate();
                try (ResultSet llaves = ps.getGeneratedKeys()) {
                    llaves.next();
                    return llaves.getInt(1);
                }
            }
        });
    }

    @Override
    public boolean existeNombre(String nombre) {
        return bd.usar(c -> {
            // La columna es COLLATE NOCASE: "ana" y "Ana" cuentan como el mismo nombre
            try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM usuarios WHERE nombre = ?")) {
                ps.setString(1, nombre);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        });
    }

    @Override
    public boolean existeAdministradorRegistrado() {
        return bd.usar(c -> {
            String sql = "SELECT 1 FROM usuarios WHERE rol = 'ADMINISTRADOR' LIMIT 1";
            try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        });
    }

    @Override
    public List<Usuario> listarJefesActivos() {
        return bd.usar(c -> {
            String sql = "SELECT " + COLUMNAS + " FROM usuarios WHERE rol = 'ADMINISTRADOR' AND activo = 1 ORDER BY id";
            try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                List<Usuario> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(mapear(rs));
                }
                return lista;
            }
        });
    }

    @Override
    public EstadoAcceso obtenerEstadoAcceso(int id) {
        return bd.usar(c -> {
            String sql = "SELECT intentos_fallidos, bloqueado_hasta FROM usuarios WHERE id = ?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return EstadoAcceso.LIMPIO;
                    }
                    long hasta = rs.getLong("bloqueado_hasta");
                    Instant fin = rs.wasNull() ? null : Instant.ofEpochMilli(hasta);
                    return new EstadoAcceso(rs.getInt("intentos_fallidos"), fin);
                }
            }
        });
    }

    @Override
    public void guardarEstadoAcceso(int id, EstadoAcceso estado) {
        bd.usar(c -> {
            String sql = "UPDATE usuarios SET intentos_fallidos = ?, bloqueado_hasta = ? WHERE id = ?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, estado.intentos());
                if (estado.bloqueadoHasta() == null) {
                    ps.setNull(2, Types.INTEGER);
                } else {
                    ps.setLong(2, estado.bloqueadoHasta().toEpochMilli());
                }
                ps.setInt(3, id);
                return ps.executeUpdate();
            }
        });
    }

    private static Usuario mapear(ResultSet rs) throws SQLException {
        return new Usuario(
                rs.getInt("id"),
                rs.getString("nombre"),
                Rol.valueOf(rs.getString("rol")),
                rs.getInt("activo") == 1);
    }
}
