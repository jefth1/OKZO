package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.Caja.LineaVendida;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Caja.Renglon;
import com.pos.core.model.Caja.ResumenVenta;
import com.pos.core.model.Caja.VentaDetalle;
import com.pos.core.model.Caja.VentaPausada;
import com.pos.core.model.Unidad;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Implementación SQLite de {@link VentaDAO}. */
public class VentaDAOSQLite implements VentaDAO {

    private final ConexionBD bd;

    public VentaDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @Override
    public long guardarPausada(long turnoId, int usuarioId, String nota, String fecha, long total,
                               List<Renglon> renglones) {
        return bd.usar(c -> {
            String sql = "INSERT INTO ventas (turno_id, usuario_id, estado, nota, creada_en, total_centavos) "
                    + "VALUES (?, ?, 'PAUSADA', ?, ?, ?)";
            long id;
            try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, turnoId);
                ps.setInt(2, usuarioId);
                ps.setString(3, nota);
                ps.setString(4, fecha);
                ps.setLong(5, total);
                ps.executeUpdate();
                id = llaveGenerada(ps);
            }
            insertarRenglones(c, id, renglones);
            return id;
        });
    }

    @Override
    public List<VentaPausada> pausadas(long turnoId) {
        return bd.usar(c -> {
            String sql = "SELECT id, nota, creada_en, total_centavos FROM ventas "
                    + "WHERE turno_id = ? AND estado = 'PAUSADA' ORDER BY id";
            List<VentaPausada> lista = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setLong(1, turnoId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        long id = rs.getLong("id");
                        lista.add(new VentaPausada(id, rs.getString("nota"), rs.getString("creada_en"),
                                rs.getLong("total_centavos"), renglones(c, id)));
                    }
                }
            }
            return lista;
        });
    }

    @Override
    public Optional<VentaPausada> pausada(long ventaId, long turnoId) {
        return pausadas(turnoId).stream().filter(v -> v.id() == ventaId).findFirst();
    }

    @Override
    public boolean marcarReanudada(long ventaId, String toma) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE ventas SET estado = 'REANUDADA', toma = ? WHERE id = ? AND estado = 'PAUSADA'")) {
                ps.setString(1, toma);
                ps.setLong(2, ventaId);
                return ps.executeUpdate() == 1;
            }
        });
    }

    @Override
    public int liberarReanudadas(long turnoId, String tomaEnPantalla) {
        return bd.usar(c -> {
            // "toma IS NOT ?" es la comparación de SQLite que trata NULL como un valor más
            String sql = "UPDATE ventas SET estado = 'PAUSADA', toma = NULL WHERE turno_id = ? "
                    + "AND estado = 'REANUDADA' AND toma IS NOT ?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setLong(1, turnoId);
                ps.setString(2, tomaEnPantalla);
                return ps.executeUpdate();
            }
        });
    }

    @Override
    public boolean tomaVigente(long ventaId, String toma) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT 1 FROM ventas WHERE id = ? AND estado = 'REANUDADA' AND toma = ?")) {
                ps.setLong(1, ventaId);
                ps.setString(2, toma);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        });
    }

    @Override
    public void eliminarPausada(long ventaId) {
        bd.usar(c -> {
            // ON DELETE CASCADE borra sus renglones
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM ventas WHERE id = ? AND estado = 'PAUSADA'")) {
                ps.setLong(1, ventaId);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("La venta " + ventaId + " no está en pausa");
                }
                return null;
            }
        });
    }

    @Override
    public boolean eliminarReanudada(long ventaId, String toma) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM ventas WHERE id = ? AND estado = 'REANUDADA' AND toma = ?")) {
                ps.setLong(1, ventaId);
                ps.setString(2, toma);
                return ps.executeUpdate() == 1;
            }
        });
    }

    @Override
    public int contarPendientes(long turnoId) {
        return bd.usar(c -> {
            String sql = "SELECT COUNT(*) FROM ventas WHERE turno_id = ? AND estado IN ('PAUSADA', 'REANUDADA')";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setLong(1, turnoId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getInt(1);
                }
            }
        });
    }

    @Override
    public long siguienteFolio() {
        return bd.usar(c -> {
            try (Statement s = c.createStatement();
                 // El mayor entre el último folio + 1 y el mínimo de la tienda (V9: tras restaurar una copia, los
                 // folios ya entregados después de ella no se repiten)
                 ResultSet rs = s.executeQuery("SELECT MAX(COALESCE((SELECT MAX(folio) FROM ventas), 0) + 1, "
                         + "COALESCE((SELECT folio_minimo FROM tienda WHERE id = 1), 1))")) {
                rs.next();
                return rs.getLong(1);
            }
        });
    }

    @Override
    public long guardarCobrada(long folio, long turnoId, int usuarioId, String fecha, long total, long cambio,
                               List<Renglon> renglones, List<Pago> pagos) {
        return bd.usar(c -> {
            String sql = "INSERT INTO ventas (folio, turno_id, usuario_id, estado, creada_en, cobrada_en, "
                    + "total_centavos, cambio_centavos) VALUES (?, ?, ?, 'COBRADA', ?, ?, ?, ?)";
            long id;
            try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, folio);
                ps.setLong(2, turnoId);
                ps.setInt(3, usuarioId);
                ps.setString(4, fecha);
                ps.setString(5, fecha);
                ps.setLong(6, total);
                ps.setLong(7, cambio);
                ps.executeUpdate();
                id = llaveGenerada(ps);
            }
            insertarRenglones(c, id, renglones);
            // El costo se congela al cobrar (ganancia estimada de Reportes): el de UNA pieza en este momento, también en
            // los paquetes (Reportes cuenta las piezas)
            try (PreparedStatement ps = c.prepareStatement("UPDATE venta_lineas SET costo_unitario_centavos = "
                    + "(SELECT p.costo_centavos FROM productos p WHERE p.id = venta_lineas.producto_id) WHERE venta_id = ?")) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
            String sqlPago = "INSERT INTO pagos (venta_id, metodo, monto_centavos, referencia) VALUES (?, ?, ?, ?)";
            try (PreparedStatement ps = c.prepareStatement(sqlPago)) {
                for (Pago p : pagos) {
                    ps.setLong(1, id);
                    ps.setString(2, p.metodo().name());
                    ps.setLong(3, p.montoCentavos());
                    ps.setString(4, p.referencia());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return id;
        });
    }

    @Override
    public void anotar(long ventaId, String nota) {
        bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE ventas SET nota = ? WHERE id = ?")) {
                ps.setString(1, nota);
                ps.setLong(2, ventaId);
                return ps.executeUpdate();
            }
        });
    }

    @Override
    public String nota(long ventaId) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT nota FROM ventas WHERE id = ?")) {
                ps.setLong(1, ventaId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() && rs.getString(1) != null ? rs.getString(1) : "";
                }
            }
        });
    }

    @Override
    public List<ResumenVenta> cobradasDelTurno(long turnoId) {
        return bd.usar(c -> {
            String sql = "SELECT v.id, v.folio, v.cobrada_en, v.total_centavos, "
                    + "(SELECT group_concat(DISTINCT metodo) FROM pagos p WHERE p.venta_id = v.id) AS metodos, "
                    + "(SELECT COALESCE(SUM(cantidad / 1000), 0) FROM venta_lineas l "
                    + "   WHERE l.venta_id = v.id AND l.unidad = 'PIEZA') AS piezas, "
                    + "(SELECT COUNT(*) FROM venta_lineas l WHERE l.venta_id = v.id AND l.unidad = 'KG') AS granel "
                    + "FROM ventas v WHERE v.turno_id = ? AND v.estado = 'COBRADA' ORDER BY v.folio DESC";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setLong(1, turnoId);
                try (ResultSet rs = ps.executeQuery()) {
                    List<ResumenVenta> lista = new ArrayList<>();
                    while (rs.next()) {
                        lista.add(new ResumenVenta(rs.getLong("id"), rs.getLong("folio"), rs.getString("cobrada_en"),
                                articulos(rs.getLong("piezas"), rs.getLong("granel")),
                                rs.getLong("total_centavos"), metodos(rs.getString("metodos"))));
                    }
                    return lista;
                }
            }
        });
    }

    @Override
    public Map<MetodoPago, Long> pagosPorMetodo(long turnoId) {
        return bd.usar(c -> {
            String sql = "SELECT p.metodo, SUM(p.monto_centavos) FROM pagos p JOIN ventas v ON v.id = p.venta_id "
                    + "WHERE v.turno_id = ? AND v.estado = 'COBRADA' GROUP BY p.metodo";
            Map<MetodoPago, Long> totales = new EnumMap<>(MetodoPago.class);
            for (MetodoPago m : MetodoPago.values()) {
                totales.put(m, 0L);
            }
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setLong(1, turnoId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        totales.put(MetodoPago.valueOf(rs.getString(1)), rs.getLong(2));
                    }
                }
            }
            return totales;
        });
    }

    @Override
    public long cambioDelTurno(long turnoId) {
        return bd.usar(c -> {
            String sql = "SELECT COALESCE(SUM(cambio_centavos), 0) FROM ventas WHERE turno_id = ? AND estado = 'COBRADA'";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setLong(1, turnoId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getLong(1);
                }
            }
        });
    }

    @Override
    public Optional<VentaDetalle> buscarPorFolio(long folio) {
        return bd.usar(c -> {
            String sql = "SELECT v.id, v.folio, v.cobrada_en, v.total_centavos, v.cambio_centavos, u.nombre AS cajero "
                    + "FROM ventas v JOIN usuarios u ON u.id = v.usuario_id WHERE v.folio = ? AND v.estado = 'COBRADA'";
            long id;
            String cobradaEn;
            String cajero;
            long total;
            long cambio;
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setLong(1, folio);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    id = rs.getLong("id");
                    cobradaEn = rs.getString("cobrada_en");
                    cajero = rs.getString("cajero");
                    total = rs.getLong("total_centavos");
                    cambio = rs.getLong("cambio_centavos");
                }
            }
            String sqlLineas = "SELECT l.id, l.producto_id, l.nombre, l.unidad, l.cantidad, l.precio_unitario_centavos, "
                    + "l.importe_centavos, l.piezas, COALESCE(SUM(d.cantidad), 0) AS devuelto, "
                    + "COALESCE(SUM(d.importe_centavos), 0) AS importe_devuelto "
                    + "FROM venta_lineas l LEFT JOIN devolucion_lineas d ON d.venta_linea_id = l.id "
                    + "WHERE l.venta_id = ? GROUP BY l.id ORDER BY l.renglon";
            List<LineaVendida> lineas = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(sqlLineas)) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        lineas.add(new LineaVendida(rs.getLong("id"), rs.getLong("producto_id"), rs.getString("nombre"),
                                Unidad.valueOf(rs.getString("unidad")), rs.getLong("cantidad"), rs.getLong("devuelto"),
                                rs.getLong("precio_unitario_centavos"), rs.getLong("importe_centavos"),
                                rs.getLong("importe_devuelto"), rs.getInt("piezas")));
                    }
                }
            }
            List<Pago> pagos = new ArrayList<>();
            String sqlPagos = "SELECT metodo, monto_centavos, referencia FROM pagos WHERE venta_id = ? ORDER BY id";
            try (PreparedStatement ps = c.prepareStatement(sqlPagos)) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        pagos.add(new Pago(MetodoPago.valueOf(rs.getString(1)), rs.getLong(2), rs.getString(3)));
                    }
                }
            }
            return Optional.of(new VentaDetalle(id, folio, cobradaEn, cajero, total, cambio, lineas, pagos));
        });
    }

    private static void insertarRenglones(Connection c, long ventaId, List<Renglon> renglones) throws SQLException {
        String sql = "INSERT INTO venta_lineas (venta_id, renglon, producto_id, nombre, unidad, es_alcohol, cantidad, "
                + "precio_unitario_centavos, importe_centavos, paquete_id, piezas) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            int numero = 1;
            for (Renglon r : renglones) {
                ps.setLong(1, ventaId);
                ps.setInt(2, numero++);
                ps.setLong(3, r.productoId());
                ps.setString(4, r.nombre());
                ps.setString(5, r.unidad().name());
                ps.setInt(6, r.esAlcohol() ? 1 : 0);
                ps.setLong(7, r.cantidad());
                ps.setLong(8, r.precioUnitarioCentavos());
                ps.setLong(9, r.importeCentavos());
                ps.setObject(10, r.paqueteId());
                ps.setInt(11, r.piezas());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private static List<Renglon> renglones(Connection c, long ventaId) throws SQLException {
        String sql = "SELECT producto_id, nombre, unidad, es_alcohol, cantidad, precio_unitario_centavos, paquete_id, piezas "
                + "FROM venta_lineas WHERE venta_id = ? ORDER BY renglon";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, ventaId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Renglon> lista = new ArrayList<>();
                while (rs.next()) {
                    long paquete = rs.getLong("paquete_id");
                    Long paqueteId = rs.wasNull() ? null : paquete;
                    lista.add(new Renglon(rs.getLong("producto_id"), rs.getString("nombre"),
                            Unidad.valueOf(rs.getString("unidad")), rs.getInt("es_alcohol") == 1,
                            rs.getLong("cantidad"), rs.getLong("precio_unitario_centavos"), paqueteId, rs.getInt("piezas")));
                }
                return lista;
            }
        }
    }

    private static long llaveGenerada(PreparedStatement ps) throws SQLException {
        try (ResultSet llaves = ps.getGeneratedKeys()) {
            llaves.next();
            return llaves.getLong(1);
        }
    }

    /** "5 pzas", "1 pza + 2 a granel", "3 a granel". */
    private static String articulos(long piezas, long granel) {
        List<String> partes = new ArrayList<>();
        if (piezas > 0) {
            partes.add(piezas + (piezas == 1 ? " pza" : " pzas"));
        }
        if (granel > 0) {
            partes.add(granel + " a granel");
        }
        return String.join(" + ", partes);
    }

    /** "EFECTIVO,TARJETA" → "Efectivo, Tarjeta". */
    private static String metodos(String nombres) {
        if (nombres == null || nombres.isBlank()) {
            return "";
        }
        return Arrays.stream(nombres.split(","))
                .map(n -> MetodoPago.valueOf(n.trim()).etiqueta())
                .sorted()
                .collect(Collectors.joining(", "));
    }
}
