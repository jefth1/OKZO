package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

/** Implementación SQLite de {@link DevolucionDAO}. */
public class DevolucionDAOSQLite implements DevolucionDAO {

    private final ConexionBD bd;

    public DevolucionDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @Override
    public long guardar(long ventaId, long turnoId, int usuarioId, int autorizoId, String fecha, long total, long aFiado,
                        List<LineaDevuelta> lineas) {
        return bd.usar(c -> {
            String sql = "INSERT INTO devoluciones (venta_id, turno_id, usuario_id, autorizo_id, creada_en, total_centavos, "
                    + "a_fiado_centavos) VALUES (?, ?, ?, ?, ?, ?, ?)";
            long id;
            try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, ventaId);
                ps.setLong(2, turnoId);
                ps.setInt(3, usuarioId);
                ps.setInt(4, autorizoId);
                ps.setString(5, fecha);
                ps.setLong(6, total);
                ps.setLong(7, aFiado);
                ps.executeUpdate();
                try (ResultSet llaves = ps.getGeneratedKeys()) {
                    llaves.next();
                    id = llaves.getLong(1);
                }
            }
            String sqlLinea = "INSERT INTO devolucion_lineas (devolucion_id, venta_linea_id, cantidad, importe_centavos) "
                    + "VALUES (?, ?, ?, ?)";
            try (PreparedStatement ps = c.prepareStatement(sqlLinea)) {
                for (LineaDevuelta l : lineas) {
                    ps.setLong(1, id);
                    ps.setLong(2, l.ventaLineaId());
                    ps.setLong(3, l.cantidad());
                    ps.setLong(4, l.importeCentavos());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return id;
        });
    }

    @Override
    public long totalDelTurno(long turnoId) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT COALESCE(SUM(total_centavos - a_fiado_centavos), 0) FROM devoluciones WHERE turno_id = ?")) {
                ps.setLong(1, turnoId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getLong(1);
                }
            }
        });
    }
}
