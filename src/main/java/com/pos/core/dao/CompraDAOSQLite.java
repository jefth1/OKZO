package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.Finanzas.Compra;
import com.pos.core.model.Finanzas.Pago;
import com.pos.core.model.Finanzas.ProductoDeProveedor;
import com.pos.core.model.Finanzas.ResumenProveedor;
import com.pos.core.model.Finanzas.TotalPorNombre;
import com.pos.core.model.Producto;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** {@link CompraDAO} sobre SQLite. */
public class CompraDAOSQLite implements CompraDAO {

    private static final String DE_LA_COMPRA = "FROM movimientos_inventario m JOIN productos pr ON pr.id = m.producto_id "
            + "WHERE m.compra_id = c.id AND m.tipo = 'ENTRADA'";

    private static final String COMPRAS = "SELECT c.id AS id, c.proveedor_id AS proveedor_id, p.nombre AS proveedor, "
            + "c.fecha AS fecha, c.total_centavos AS total, c.pago AS pago, c.pagada_en AS pagada_en, c.nota AS nota, "
            + "u.nombre AS usuario, (SELECT COUNT(DISTINCT m.producto_id) " + DE_LA_COMPRA + ") AS productos, "
            + "(SELECT COALESCE(SUM(m.importe_compra_centavos), 0) " + DE_LA_COMPRA + ") AS detallado, "
            + "(SELECT GROUP_CONCAT(DISTINCT pr.nombre) " + DE_LA_COMPRA + ") AS detalle, "
            + "c.anulada_en IS NOT NULL AS anulada "
            + "FROM compras c JOIN proveedores p ON p.id = c.proveedor_id JOIN usuarios u ON u.id = c.usuario_id ";

    /** Entradas con costo que no son de ninguna compra: se registraron una por una desde Inventario. */
    private static final String SUELTAS = "SELECT NULL AS id, m.proveedor_id AS proveedor_id, p.nombre AS proveedor, "
            + "m.fecha AS fecha, m.importe_compra_centavos AS total, NULL AS pago, NULL AS pagada_en, '' AS nota, "
            + "u.nombre AS usuario, 1 AS productos, m.importe_compra_centavos AS detallado, pr.nombre AS detalle, "
            + "0 AS anulada FROM movimientos_inventario m JOIN proveedores p ON p.id = m.proveedor_id "
            + "JOIN usuarios u ON u.id = m.usuario_id JOIN productos pr ON pr.id = m.producto_id "
            + "WHERE m.compra_id IS NULL AND m.importe_compra_centavos IS NOT NULL ";

    /** Lo que se gastó en mercancía: cada compra vigente y cada entrada suelta con costo. */
    private static final String GASTADO = "SELECT proveedor_id, fecha, total_centavos AS monto FROM compras "
            + "WHERE anulada_en IS NULL UNION ALL SELECT proveedor_id, fecha, importe_compra_centavos "
            + "FROM movimientos_inventario WHERE compra_id IS NULL AND importe_compra_centavos IS NOT NULL";

    /** Entradas que fueron una compra (no el inventario inicial de un producto) y que siguen vigentes. */
    private static final String ES_COMPRA = "m.tipo = 'ENTRADA' AND m.proveedor_id = ? AND x.anulada_en IS NULL "
            + "AND (m.importe_compra_centavos IS NOT NULL OR m.referencia LIKE 'Entrada%') ";

    private final ConexionBD bd;

    public CompraDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @Override
    public long insertar(long proveedorId, int usuarioId, String fecha, long total, Pago pago, String pagadaEn,
                         String nota) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO compras (proveedor_id, usuario_id, fecha, "
                    + "total_centavos, pago, pagada_en, nota) VALUES (?, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, proveedorId);
                ps.setInt(2, usuarioId);
                ps.setString(3, fecha);
                ps.setLong(4, total);
                ps.setString(5, pago.name());
                ps.setString(6, pagadaEn);
                ps.setString(7, nota);
                ps.executeUpdate();
                try (ResultSet llaves = ps.getGeneratedKeys()) {
                    llaves.next();
                    return llaves.getLong(1);
                }
            }
        });
    }

    @Override
    public Optional<Compra> buscar(long id) {
        return compras(COMPRAS + "WHERE c.id = ?", id).stream().findFirst();
    }

    @Override
    public void cambiarPago(long id, Pago pago, String pagadaEn) {
        actualizar("UPDATE compras SET pago = ?, pagada_en = ? WHERE id = ?", pago.name(), pagadaEn, id);
    }

    @Override
    public void anular(long id, int jefeId, String fecha) {
        actualizar("UPDATE compras SET anulada_en = ?, anulada_por = ? WHERE id = ? AND anulada_en IS NULL", fecha,
                jefeId, id);
    }

    @Override
    public Map<Long, Long> entradas(long compraId) {
        Map<Long, Long> cantidades = new LinkedHashMap<>();
        consultar("SELECT producto_id, SUM(cantidad) FROM movimientos_inventario WHERE compra_id = ? AND tipo = 'ENTRADA' "
                + "GROUP BY producto_id ORDER BY MIN(id)", rs -> cantidades.put(rs.getLong(1), rs.getLong(2)), compraId);
        return cantidades;
    }

    @Override
    public List<Compra> deProveedor(long proveedorId, int limite) {
        return compras("SELECT * FROM (" + COMPRAS + "WHERE c.proveedor_id = ? UNION ALL " + SUELTAS
                + "AND m.proveedor_id = ?) ORDER BY fecha DESC, id DESC LIMIT ?", proveedorId, proveedorId, limite);
    }

    @Override
    public List<Compra> porPagar(long proveedorId) {
        return compras(COMPRAS + "WHERE c.proveedor_id = ? AND c.pago = 'PENDIENTE' AND c.anulada_en IS NULL "
                + "ORDER BY c.fecha, c.id", proveedorId);
    }

    @Override
    public Optional<Compra> sinDetallar(long proveedorId, String desde, String hoy) {
        return compras("SELECT * FROM (" + COMPRAS + "WHERE c.proveedor_id = ? AND c.anulada_en IS NULL AND c.fecha >= ?) s "
                + "WHERE productos = 0 OR (detallado < total AND EXISTS (SELECT 1 FROM movimientos_inventario m "
                + "WHERE m.compra_id = s.id AND m.fecha >= ?)) ORDER BY fecha DESC, id DESC LIMIT 1", proveedorId, desde, hoy)
                .stream().findFirst();
    }

    @Override
    public List<ProductoDeProveedor> productosDe(long proveedorId) {
        String sql = "SELECT " + ProductoDAOSQLite.COLUMNAS + ", e.ultima, COALESCE(e.llegaron, 0) AS llegaron, "
                + "COALESCE(e.gastado, 0) AS gastado, COALESCE((SELECT m.costo_unitario_centavos "
                + "FROM movimientos_inventario m LEFT JOIN compras x ON x.id = m.compra_id WHERE m.producto_id = productos.id "
                + "AND m.costo_unitario_centavos IS NOT NULL AND " + ES_COMPRA + "ORDER BY m.fecha DESC, m.id DESC LIMIT 1), "
                + "costo_centavos) AS ultimo_costo FROM productos LEFT JOIN (SELECT m.producto_id AS comprado, "
                + "MAX(m.fecha) AS ultima, SUM(m.cantidad) AS llegaron, SUM(m.importe_compra_centavos) AS gastado "
                + "FROM movimientos_inventario m LEFT JOIN compras x ON x.id = m.compra_id WHERE " + ES_COMPRA
                + "GROUP BY m.producto_id) e ON e.comprado = productos.id "
                + "WHERE activo = 1 AND por_aprobar = 0 AND (proveedor_id = ? OR e.comprado IS NOT NULL) "
                + "ORDER BY nombre_busqueda";
        List<ProductoDeProveedor> lista = new ArrayList<>();
        consultar(sql, rs -> {
            Producto p = ProductoDAOSQLite.mapear(rs);
            lista.add(new ProductoDeProveedor(p, rs.getString("ultima"), rs.getLong("ultimo_costo"),
                    rs.getLong("llegaron"), rs.getLong("gastado")));
        }, proveedorId, proveedorId, proveedorId);
        return lista;
    }

    @Override
    public Map<Long, ResumenProveedor> resumenes(String inicioMes) {
        Map<Long, ResumenProveedor> mapa = new HashMap<>();
        // Una entrada sin costo no suma dinero, pero sí dice cuándo vino por última vez
        consultar("SELECT g.proveedor_id, MAX(g.fecha), SUM(CASE WHEN g.fecha >= ? THEN g.monto ELSE 0 END), SUM(g.monto), "
                + "(SELECT COALESCE(SUM(c.total_centavos), 0) FROM compras c WHERE c.proveedor_id = g.proveedor_id "
                + "AND c.pago = 'PENDIENTE' AND c.anulada_en IS NULL) FROM (" + GASTADO + " UNION ALL "
                + "SELECT proveedor_id, fecha, 0 FROM movimientos_inventario WHERE tipo = 'ENTRADA' AND compra_id IS NULL "
                + "AND importe_compra_centavos IS NULL AND referencia LIKE 'Entrada%') g "
                + "WHERE g.proveedor_id IS NOT NULL GROUP BY g.proveedor_id",
                rs -> mapa.put(rs.getLong(1), new ResumenProveedor(rs.getLong(1), rs.getString(2), rs.getLong(3),
                        rs.getLong(4), rs.getLong(5))), inicioMes);
        return mapa;
    }

    @Override
    public List<TotalPorNombre> invertido(String desde, String hasta) {
        List<TotalPorNombre> lista = new ArrayList<>();
        consultar("SELECT COALESCE(p.nombre, 'Sin proveedor'), COUNT(DISTINCT substr(g.fecha, 1, 10)), SUM(g.monto) "
                + "FROM (" + GASTADO + ") g LEFT JOIN proveedores p ON p.id = g.proveedor_id "
                + "WHERE g.fecha >= ? AND g.fecha < ? GROUP BY g.proveedor_id ORDER BY SUM(g.monto) DESC",
                rs -> lista.add(new TotalPorNombre(rs.getString(1), rs.getInt(2), rs.getLong(3))), desde, hasta);
        return lista;
    }

    @Override
    public long enMercancia() {
        long[] total = new long[1];
        consultar("SELECT COALESCE(SUM((existencia * costo_centavos + 500) / 1000), 0) FROM productos "
                + "WHERE activo = 1 AND existencia > 0", rs -> total[0] = rs.getLong(1));
        return total[0];
    }

    @Override
    public long totalPorPagar() {
        long[] total = new long[1];
        consultar("SELECT COALESCE(SUM(total_centavos), 0) FROM compras WHERE pago = 'PENDIENTE' AND anulada_en IS NULL",
                rs -> total[0] = rs.getLong(1));
        return total[0];
    }

    // ---------- Apoyo ----------

    @FunctionalInterface
    private interface Fila {
        void leer(ResultSet rs) throws SQLException;
    }

    private void consultar(String sql, Fila fila, Object... parametros) {
        bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (int i = 0; i < parametros.length; i++) {
                    ps.setObject(i + 1, parametros[i]);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        fila.leer(rs);
                    }
                }
                return null;
            }
        });
    }

    private void actualizar(String sql, Object... parametros) {
        bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (int i = 0; i < parametros.length; i++) {
                    ps.setObject(i + 1, parametros[i]);
                }
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("La compra no existe o ya estaba anulada");
                }
                return null;
            }
        });
    }

    private List<Compra> compras(String sql, Object... parametros) {
        List<Compra> lista = new ArrayList<>();
        consultar(sql, rs -> {
            long id = rs.getLong("id");
            Long idONulo = rs.wasNull() ? null : id;
            String pago = rs.getString("pago");
            String detalle = rs.getString("detalle");
            lista.add(new Compra(idONulo, rs.getLong("proveedor_id"), rs.getString("proveedor"), rs.getString("fecha"),
                    rs.getLong("total"), pago == null ? null : Pago.valueOf(pago), rs.getString("pagada_en"),
                    rs.getString("nota"), rs.getString("usuario"), rs.getInt("productos"), rs.getLong("detallado"),
                    detalle == null ? "" : detalle.replaceAll(",\\s*", ", "), rs.getBoolean("anulada")));
        }, parametros);
        return lista;
    }
}
