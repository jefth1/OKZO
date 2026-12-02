package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.Caja.Turno;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

/** Implementación SQLite de {@link TurnoDAO}. */
public class TurnoDAOSQLite implements TurnoDAO {

    private static final String COLUMNAS = "id, abierto_por, abierto_en, fondo_centavos, cerrado_por, cerrado_en, "
            + "esperado_centavos, contado_centavos, diferencia_centavos";

    private final ConexionBD bd;

    public TurnoDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @Override
    public Optional<Turno> abierto() {
        return consultar("SELECT " + COLUMNAS + " FROM turnos WHERE cerrado_en IS NULL", null);
    }

    @Override
    public Optional<Turno> buscar(long id) {
        return consultar("SELECT " + COLUMNAS + " FROM turnos WHERE id = ?", id);
    }

    private Optional<Turno> consultar(String sql, Long id) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                if (id != null) {
                    ps.setLong(1, id);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public long abrir(int usuarioId, String fecha, long fondoCentavos) {
        return bd.usar(c -> {
            String sql = "INSERT INTO turnos (abierto_por, abierto_en, fondo_centavos) VALUES (?, ?, ?)";
            try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, usuarioId);
                ps.setString(2, fecha);
                ps.setLong(3, fondoCentavos);
                ps.executeUpdate();
                try (ResultSet llaves = ps.getGeneratedKeys()) {
                    llaves.next();
                    return llaves.getLong(1);
                }
            }
        });
    }

    @Override
    public void cerrar(long turnoId, int usuarioId, String fecha, long esperado, long contado, long diferencia) {
        bd.usar(c -> {
            String sql = "UPDATE turnos SET cerrado_por = ?, cerrado_en = ?, esperado_centavos = ?, "
                    + "contado_centavos = ?, diferencia_centavos = ? WHERE id = ? AND cerrado_en IS NULL";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, usuarioId);
                ps.setString(2, fecha);
                ps.setLong(3, esperado);
                ps.setLong(4, contado);
                ps.setLong(5, diferencia);
                ps.setLong(6, turnoId);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("El turno " + turnoId + " no está abierto");
                }
                return null;
            }
        });
    }

    private static Long largoONulo(ResultSet rs, String columna) throws SQLException {
        long valor = rs.getLong(columna);
        return rs.wasNull() ? null : valor;
    }

    /** También lo usa {@link ReporteDAOSQLite} para el historial de cortes. */
    static Turno mapear(ResultSet rs) throws SQLException {
        int cerradoPor = rs.getInt("cerrado_por");
        Integer cerradoPorONulo = rs.wasNull() ? null : cerradoPor;
        return new Turno(
                rs.getLong("id"),
                rs.getInt("abierto_por"),
                rs.getString("abierto_en"),
                rs.getLong("fondo_centavos"),
                cerradoPorONulo,
                rs.getString("cerrado_en"),
                largoONulo(rs, "esperado_centavos"),
                largoONulo(rs, "contado_centavos"),
                largoONulo(rs, "diferencia_centavos"));
    }
}
