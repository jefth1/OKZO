package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Fiado.AbonosTurno;
import com.pos.core.model.Fiado.Cuenta;
import com.pos.core.model.Fiado.DeVenta;
import com.pos.core.model.Fiado.Movimiento;
import com.pos.core.model.Fiado.Tipo;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** {@link FiadoDAO} sobre SQLite. */
public class FiadoDAOSQLite implements FiadoDAO {

    private static final String CUENTA = "SELECT * FROM (SELECT c.id, c.nombre, c.telefono, c.activo, c.fiado, "
            + "c.limite_fiado_centavos, "
            + "(SELECT COALESCE(SUM(f.monto_centavos), 0) FROM fiado f WHERE f.cliente_id = c.id AND f.anulado_en IS NULL) AS debe, "
            + "(SELECT MAX(f.fecha) FROM fiado f WHERE f.cliente_id = c.id AND f.tipo = 'ABONO' AND f.anulado_en IS NULL) "
            + "  AS ultimo_abono FROM clientes c) ";

    /** quedo = lo que debía después de cada movimiento, sin los anulados. */
    private static final String MOVIMIENTO = "SELECT f.id, f.cliente_id, f.tipo, f.monto_centavos, "
            + "(SELECT COALESCE(SUM(x.monto_centavos), 0) FROM fiado x WHERE x.cliente_id = f.cliente_id AND x.id <= f.id "
            + "  AND x.anulado_en IS NULL) AS quedo, "
            + "v.folio, f.metodo, f.dinero_id, f.detalle, u.nombre AS usuario, f.fecha, f.anulado_en IS NOT NULL AS anulado "
            + "FROM fiado f JOIN usuarios u ON u.id = f.usuario_id LEFT JOIN ventas v ON v.id = f.venta_id ";

    private final ConexionBD bd;

    public FiadoDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @FunctionalInterface
    private interface Fila<T> {
        T leer(ResultSet rs) throws SQLException;
    }

    private <T> List<T> consultar(String sql, Fila<T> fila, Object... parametros) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                poner(ps, parametros);
                try (ResultSet rs = ps.executeQuery()) {
                    List<T> lista = new ArrayList<>();
                    while (rs.next()) {
                        lista.add(fila.leer(rs));
                    }
                    return lista;
                }
            }
        });
    }

    private static void poner(PreparedStatement ps, Object... parametros) throws SQLException {
        for (int i = 0; i < parametros.length; i++) {
            ps.setObject(i + 1, parametros[i]);
        }
    }

    @Override
    public List<Cuenta> cuentas() {
        return consultar(CUENTA + "WHERE (activo = 1 AND fiado = 1) OR debe <> 0 ORDER BY nombre COLLATE NOCASE",
                FiadoDAOSQLite::cuenta);
    }

    @Override
    public Optional<Cuenta> cuenta(long clienteId) {
        return consultar(CUENTA + "WHERE id = ?", FiadoDAOSQLite::cuenta, clienteId).stream().findFirst();
    }

    private static Cuenta cuenta(ResultSet rs) throws SQLException {
        return new Cuenta(rs.getLong("id"), rs.getString("nombre"), rs.getString("telefono"), rs.getBoolean("activo"),
                rs.getBoolean("fiado"), largoONulo(rs, "limite_fiado_centavos"), rs.getLong("debe"),
                rs.getString("ultimo_abono"));
    }

    @Override
    public void autorizar(long clienteId, boolean autorizado, Long limiteCentavos) {
        escribir("UPDATE clientes SET fiado = ?, limite_fiado_centavos = ? WHERE id = ?", autorizado ? 1 : 0,
                limiteCentavos, clienteId);
    }

    @Override
    public long insertar(long clienteId, Tipo tipo, long monto, Long ventaId, Long dineroId, Long turnoId,
                         MetodoPago metodo, String detalle, int usuarioId, String fecha) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO fiado (cliente_id, tipo, monto_centavos, venta_id, "
                    + "dinero_id, turno_id, metodo, detalle, usuario_id, fecha) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                poner(ps, clienteId, tipo.name(), monto, ventaId, dineroId, turnoId, metodo == null ? "" : metodo.name(),
                        detalle, usuarioId, fecha);
                ps.executeUpdate();
                try (ResultSet llaves = ps.getGeneratedKeys()) {
                    llaves.next();
                    return llaves.getLong(1);
                }
            }
        });
    }

    @Override
    public List<Movimiento> movimientos(long clienteId, int limite) {
        return consultar(MOVIMIENTO + "WHERE f.cliente_id = ? ORDER BY f.id DESC LIMIT ?", FiadoDAOSQLite::movimiento,
                clienteId, limite);
    }

    @Override
    public Optional<Movimiento> abonoDe(long dineroId) {
        return consultar(MOVIMIENTO + "WHERE f.dinero_id = ?", FiadoDAOSQLite::movimiento, dineroId).stream().findFirst();
    }

    @Override
    public Optional<Movimiento> movimiento(long id) {
        return consultar(MOVIMIENTO + "WHERE f.id = ?", FiadoDAOSQLite::movimiento, id).stream().findFirst();
    }

    @Override
    public Optional<Movimiento> cargoDeVenta(long ventaId) {
        return consultar(MOVIMIENTO + "WHERE f.venta_id = ? AND f.tipo = 'VENTA'", FiadoDAOSQLite::movimiento, ventaId)
                .stream().findFirst();
    }

    private static Movimiento movimiento(ResultSet rs) throws SQLException {
        String metodo = rs.getString("metodo");
        return new Movimiento(rs.getLong("id"), rs.getLong("cliente_id"), Tipo.valueOf(rs.getString("tipo")),
                rs.getLong("monto_centavos"), rs.getLong("quedo"), largoONulo(rs, "folio"),
                metodo.isEmpty() ? null : MetodoPago.valueOf(metodo), largoONulo(rs, "dinero_id"),
                rs.getString("detalle"), rs.getString("usuario"),
                rs.getString("fecha"), rs.getBoolean("anulado"));
    }

    @Override
    public boolean conCorte(long movimientoId) {
        return !consultar("SELECT 1 FROM fiado f JOIN turnos t ON t.id = f.turno_id WHERE f.id = ? "
                + "AND t.cerrado_en IS NOT NULL", rs -> 1, movimientoId).isEmpty();
    }

    @Override
    public void anular(long movimientoId, String fecha) {
        escribir("UPDATE fiado SET anulado_en = ? WHERE id = ? AND anulado_en IS NULL", fecha, movimientoId);
    }

    @Override
    public Optional<DeVenta> deVenta(long ventaId) {
        return consultar("SELECT f.cliente_id, c.nombre, f.monto_centavos, (SELECT COALESCE(-SUM(d.monto_centavos), 0) "
                + "FROM fiado d WHERE d.venta_id = f.venta_id AND d.tipo = 'DEVOLUCION') AS devuelto "
                + "FROM fiado f JOIN clientes c ON c.id = f.cliente_id WHERE f.venta_id = ? AND f.tipo = 'VENTA'",
                rs -> new DeVenta(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getLong(4)), ventaId)
                .stream().findFirst();
    }

    @Override
    public AbonosTurno abonosDelTurno(long turnoId) {
        return consultar("SELECT COALESCE(-SUM(CASE WHEN metodo = 'EFECTIVO' THEN monto_centavos END), 0), "
                + "COALESCE(-SUM(CASE WHEN metodo <> 'EFECTIVO' THEN monto_centavos END), 0) "
                + "FROM fiado WHERE turno_id = ? AND tipo = 'ABONO' AND anulado_en IS NULL",
                rs -> new AbonosTurno(rs.getLong(1), rs.getLong(2)), turnoId).get(0);
    }

    @Override
    public long totalPorCobrar() {
        return consultar("SELECT COALESCE(SUM(monto_centavos), 0) FROM fiado WHERE anulado_en IS NULL",
                rs -> rs.getLong(1)).get(0);
    }

    private void escribir(String sql, Object... parametros) {
        bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                poner(ps, parametros);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("No se encontró el registro de fiado " + parametros[parametros.length - 1]);
                }
                return null;
            }
        });
    }

    private static Long largoONulo(ResultSet rs, String columna) throws SQLException {
        long valor = rs.getLong(columna);
        return rs.wasNull() ? null : valor;
    }
}
