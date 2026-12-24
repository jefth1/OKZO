package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.Finanzas.Concepto;
import com.pos.core.model.Finanzas.MovimientoDinero;
import com.pos.core.model.Finanzas.TotalesDinero;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** {@link DineroDAO} sobre SQLite. */
public class DineroDAOSQLite implements DineroDAO {

    private static final String CONSULTA = "SELECT m.id, m.turno_id, m.concepto, m.monto_centavos, m.detalle, "
            + "m.compra_id, p.nombre AS proveedor, u.nombre AS usuario, m.fecha, m.anulado_en IS NOT NULL AS anulado, "
            + "m.turno_id IS NULL OR t.cerrado_en IS NULL AS abierto "
            + "FROM movimientos_dinero m JOIN usuarios u ON u.id = m.usuario_id "
            + "LEFT JOIN turnos t ON t.id = m.turno_id LEFT JOIN compras c ON c.id = m.compra_id "
            + "LEFT JOIN proveedores p ON p.id = c.proveedor_id ";

    private final ConexionBD bd;

    public DineroDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @Override
    public long insertar(Long turnoId, Concepto concepto, long monto, String detalle, Long compraId, int usuarioId,
                         String fecha) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO movimientos_dinero (turno_id, tipo, concepto, "
                    + "monto_centavos, detalle, compra_id, usuario_id, fecha) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setObject(1, turnoId, Types.BIGINT);
                ps.setString(2, concepto.tipo().name());
                ps.setString(3, concepto.name());
                ps.setLong(4, monto);
                ps.setString(5, detalle);
                ps.setObject(6, compraId, Types.BIGINT);
                ps.setInt(7, usuarioId);
                ps.setString(8, fecha);
                ps.executeUpdate();
                try (ResultSet llaves = ps.getGeneratedKeys()) {
                    llaves.next();
                    return llaves.getLong(1);
                }
            }
        });
    }

    @Override
    public Optional<MovimientoDinero> buscar(long id) {
        return consultar(CONSULTA + "WHERE m.id = ?", id).stream().findFirst();
    }

    @Override
    public Optional<MovimientoDinero> pagoDeCompra(long compraId) {
        return consultar(CONSULTA + "WHERE m.compra_id = ? AND m.anulado_en IS NULL", compraId).stream().findFirst();
    }

    @Override
    public void anular(long id, int jefeId, String fecha) {
        bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE movimientos_dinero SET anulado_en = ?, anulado_por = ? "
                    + "WHERE id = ? AND anulado_en IS NULL")) {
                ps.setString(1, fecha);
                ps.setInt(2, jefeId);
                ps.setLong(3, id);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Movimiento de dinero inexistente o ya anulado: " + id);
                }
                return null;
            }
        });
    }

    @Override
    public TotalesDinero totalesDelTurno(long turnoId) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT "
                    + "COALESCE(SUM(CASE WHEN tipo = 'ENTRADA' THEN monto_centavos END), 0), "
                    + "COALESCE(SUM(CASE WHEN tipo = 'SALIDA' THEN monto_centavos END), 0) "
                    + "FROM movimientos_dinero WHERE turno_id = ? AND anulado_en IS NULL AND concepto <> 'ABONO'")) {
                ps.setLong(1, turnoId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return new TotalesDinero(rs.getLong(1), rs.getLong(2));
                }
            }
        });
    }

    @Override
    public List<MovimientoDinero> delTurno(long turnoId) {
        return consultar(CONSULTA + "WHERE m.turno_id = ? ORDER BY m.id DESC", turnoId);
    }

    @Override
    public List<MovimientoDinero> entre(String desde, String hasta) {
        return consultar(CONSULTA + "WHERE m.fecha >= ? AND m.fecha < ? ORDER BY m.fecha DESC, m.id DESC", desde, hasta);
    }

    @Override
    public List<String> detallesUsados(Concepto concepto, int limite) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT detalle FROM movimientos_dinero WHERE concepto = ? "
                    + "AND detalle <> '' AND anulado_en IS NULL GROUP BY detalle ORDER BY COUNT(*) DESC, MAX(id) DESC LIMIT ?")) {
                ps.setString(1, concepto.name());
                ps.setInt(2, limite);
                try (ResultSet rs = ps.executeQuery()) {
                    List<String> lista = new ArrayList<>();
                    while (rs.next()) {
                        lista.add(rs.getString(1));
                    }
                    return lista;
                }
            }
        });
    }

    private List<MovimientoDinero> consultar(String sql, Object... parametros) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (int i = 0; i < parametros.length; i++) {
                    ps.setObject(i + 1, parametros[i]);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    List<MovimientoDinero> lista = new ArrayList<>();
                    while (rs.next()) {
                        lista.add(new MovimientoDinero(rs.getLong("id"), largoONulo(rs, "turno_id"),
                                Concepto.valueOf(rs.getString("concepto")), rs.getLong("monto_centavos"),
                                rs.getString("detalle"), largoONulo(rs, "compra_id"), rs.getString("proveedor"),
                                rs.getString("usuario"), rs.getString("fecha"), rs.getBoolean("anulado"),
                                rs.getBoolean("abierto")));
                    }
                    return lista;
                }
            }
        });
    }

    private static Long largoONulo(ResultSet rs, String columna) throws SQLException {
        long valor = rs.getLong(columna);
        return rs.wasNull() ? null : valor;
    }
}
