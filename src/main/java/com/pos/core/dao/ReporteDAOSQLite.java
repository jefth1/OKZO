package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.Unidad;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** {@link ReporteDAO} sobre SQLite. Todas las consultas son parametrizadas. */
public class ReporteDAOSQLite implements ReporteDAO {

    private final ConexionBD bd;

    public ReporteDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @FunctionalInterface
    private interface Fila<T> {
        T leer(ResultSet rs) throws SQLException;
    }

    private <T> List<T> consultar(String sql, String desde, String hasta, Fila<T> fila) {
        return bd.usar(c -> consultar(c, sql, desde, hasta, fila));
    }

    private static <T> List<T> consultar(Connection c, String sql, String desde, String hasta, Fila<T> fila)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, desde);
            ps.setString(2, hasta);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(fila.leer(rs));
                }
                return lista;
            }
        }
    }

    @Override
    public List<VentaFila> ventas(String desde, String hasta) {
        return consultar("SELECT v.id, v.usuario_id, u.nombre, v.cobrada_en, v.total_centavos, v.cambio_centavos "
                        + "FROM ventas v JOIN usuarios u ON u.id = v.usuario_id "
                        + "WHERE v.estado = 'COBRADA' AND v.cobrada_en >= ? AND v.cobrada_en < ? ORDER BY v.cobrada_en",
                desde, hasta, rs -> new VentaFila(rs.getLong(1), rs.getInt(2), rs.getString(3), rs.getString(4),
                        rs.getLong(5), rs.getLong(6)));
    }

    @Override
    public List<TicketFila> tickets(String desde, String hasta) {
        return consultar("SELECT v.folio, v.cobrada_en, u.nombre, v.total_centavos, v.cambio_centavos, "
                        + "(SELECT GROUP_CONCAT(DISTINCT p.metodo) FROM pagos p WHERE p.venta_id = v.id) "
                        + "FROM ventas v JOIN usuarios u ON u.id = v.usuario_id "
                        + "WHERE v.estado = 'COBRADA' AND v.cobrada_en >= ? AND v.cobrada_en < ? ORDER BY v.folio",
                desde, hasta, rs -> new TicketFila(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getLong(4),
                        rs.getLong(5), rs.getString(6) == null ? "" : rs.getString(6)));
    }

    @Override
    public List<RenglonTicketFila> renglonesDeTickets(String desde, String hasta) {
        return consultar("SELECT v.folio, l.nombre, l.unidad, l.cantidad, l.precio_unitario_centavos, l.importe_centavos "
                        + "FROM venta_lineas l JOIN ventas v ON v.id = l.venta_id "
                        + "WHERE v.estado = 'COBRADA' AND v.cobrada_en >= ? AND v.cobrada_en < ? ORDER BY v.folio, l.renglon",
                desde, hasta, rs -> new RenglonTicketFila(rs.getLong(1), rs.getString(2), Unidad.valueOf(rs.getString(3)),
                        rs.getLong(4), rs.getLong(5), rs.getLong(6)));
    }

    @Override
    public List<DevolucionFila> devoluciones(String desde, String hasta) {
        return consultar("SELECT d.usuario_id, u.nombre, d.creada_en, d.total_centavos, d.a_fiado_centavos "
                        + "FROM devoluciones d JOIN usuarios u ON u.id = d.usuario_id "
                        + "WHERE d.creada_en >= ? AND d.creada_en < ? ORDER BY d.creada_en",
                desde, hasta, rs -> new DevolucionFila(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getLong(4),
                        rs.getLong(5)));
    }

    @Override
    public List<PagoFila> pagos(String desde, String hasta) {
        return consultar("SELECT p.metodo, SUM(p.monto_centavos) FROM pagos p JOIN ventas v ON v.id = p.venta_id "
                        + "WHERE v.estado = 'COBRADA' AND v.cobrada_en >= ? AND v.cobrada_en < ? GROUP BY p.metodo",
                desde, hasta, rs -> new PagoFila(rs.getString(1), rs.getLong(2)));
    }

    @Override
    public List<LineaFila> lineasVendidas(String desde, String hasta) {
        // El nombre es el actual del producto (si lo renombraron, el reporte lo agrupa con su nombre de hoy)
        return consultar("SELECT l.producto_id, p.nombre, l.unidad, l.cantidad * l.piezas, l.importe_centavos, "
                        + "COALESCE(l.costo_unitario_centavos, p.costo_centavos), l.cantidad * l.piezas, 0 "
                        + "FROM venta_lineas l JOIN ventas v ON v.id = l.venta_id JOIN productos p ON p.id = l.producto_id "
                        + "WHERE v.estado = 'COBRADA' AND v.cobrada_en >= ? AND v.cobrada_en < ?",
                desde, hasta, ReporteDAOSQLite::linea);
    }

    @Override
    public List<LineaFila> lineasDevueltas(String desde, String hasta) {
        return consultar("SELECT l.producto_id, p.nombre, l.unidad, dl.cantidad * l.piezas, dl.importe_centavos, "
                        + "COALESCE(l.costo_unitario_centavos, p.costo_centavos), l.cantidad * l.piezas, "
                        + "(SELECT COALESCE(SUM(x.cantidad), 0) * l.piezas FROM devolucion_lineas x "
                        + "  WHERE x.venta_linea_id = dl.venta_linea_id AND x.id < dl.id) "
                        + "FROM devolucion_lineas dl JOIN devoluciones d ON d.id = dl.devolucion_id "
                        + "JOIN venta_lineas l ON l.id = dl.venta_linea_id JOIN productos p ON p.id = l.producto_id "
                        + "WHERE d.creada_en >= ? AND d.creada_en < ?",
                desde, hasta, ReporteDAOSQLite::linea);
    }

    private static LineaFila linea(ResultSet rs) throws SQLException {
        return new LineaFila(rs.getLong(1), rs.getString(2), Unidad.valueOf(rs.getString(3)), rs.getLong(4),
                rs.getLong(5), rs.getLong(6), rs.getLong(7), rs.getLong(8));
    }

    @Override
    public List<TurnoFila> turnos(String desde, String hasta) {
        return consultar("SELECT t.*, ua.nombre AS abrio, uc.nombre AS cerro, "
                        + "(SELECT COUNT(*) FROM ventas v WHERE v.turno_id = t.id AND v.estado = 'COBRADA') AS ventas, "
                        + "(SELECT COALESCE(SUM(v.total_centavos), 0) FROM ventas v "
                        + "  WHERE v.turno_id = t.id AND v.estado = 'COBRADA') AS vendido "
                        + "FROM turnos t JOIN usuarios ua ON ua.id = t.abierto_por "
                        + "LEFT JOIN usuarios uc ON uc.id = t.cerrado_por "
                        + "WHERE t.abierto_en >= ? AND t.abierto_en < ? ORDER BY t.abierto_en DESC, t.id DESC",
                desde, hasta, rs -> new TurnoFila(TurnoDAOSQLite.mapear(rs), rs.getString("abrio"),
                        rs.getString("cerro"), rs.getInt("ventas"), rs.getLong("vendido")));
    }
}
