package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.Inventario.DatosProducto;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Inventario.Movimiento;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Implementación SQLite de {@link ProductoDAO}. */
public class ProductoDAOSQLite implements ProductoDAO {

    private static final String COLUMNAS = "id, codigo_barras, nombre, categoria_id, proveedor_id, unidad, "
            + "precio_centavos, costo_centavos, existencia, stock_minimo, es_alcohol, activo";

    /** Nombre o código contienen el texto (dos parámetros: el mismo patrón de {@link #patronLike}). */
    private static final String COINCIDE_TEXTO = "(nombre LIKE ? ESCAPE '\\' OR codigo_barras LIKE ? ESCAPE '\\')";

    private final ConexionBD bd;

    public ProductoDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @Override
    public Optional<Producto> buscarPorCodigo(String codigoBarras) {
        return bd.usar(c -> {
            String sql = "SELECT " + COLUMNAS + " FROM productos WHERE codigo_barras = ? AND activo = 1";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, codigoBarras);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public Optional<Producto> buscarPorId(long id) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT " + COLUMNAS + " FROM productos WHERE id = ?")) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public List<Producto> buscarPorTexto(String texto, int limite) {
        return bd.usar(c -> {
            String patron = patronLike(texto);
            String sql = "SELECT " + COLUMNAS + " FROM productos WHERE activo = 1 AND " + COINCIDE_TEXTO
                    + " ORDER BY nombre COLLATE NOCASE LIMIT ?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, patron);
                ps.setString(2, patron);
                ps.setInt(3, limite);
                try (ResultSet rs = ps.executeQuery()) {
                    List<Producto> lista = new ArrayList<>();
                    while (rs.next()) {
                        lista.add(mapear(rs));
                    }
                    return lista;
                }
            }
        });
    }

    @Override
    public long insertar(Producto p) {
        if (p.existencia() != 0) {
            throw new IllegalArgumentException("La existencia inicial se registra como ENTRADA con moverExistencia");
        }
        return bd.usar(c -> {
            String sql = "INSERT INTO productos (codigo_barras, nombre, categoria_id, proveedor_id, unidad, "
                    + "precio_centavos, costo_centavos, existencia, stock_minimo, es_alcohol, activo) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, p.codigoBarras());
                ps.setString(2, p.nombre());
                ponerLargoONulo(ps, 3, p.categoriaId());
                ponerLargoONulo(ps, 4, p.proveedorId());
                ps.setString(5, p.unidad().name());
                ps.setLong(6, p.precioCentavos());
                ps.setLong(7, p.costoCentavos());
                ps.setLong(8, p.existencia());
                ps.setLong(9, p.stockMinimo());
                ps.setInt(10, p.esAlcohol() ? 1 : 0);
                ps.setInt(11, p.activo() ? 1 : 0);
                ps.executeUpdate();
                try (ResultSet llaves = ps.getGeneratedKeys()) {
                    llaves.next();
                    return llaves.getLong(1);
                }
            }
        });
    }

    @Override
    public void moverExistencia(long productoId, long delta, TipoMovimiento tipo, String referencia,
                                int usuarioId, String fecha) {
        moverExistencia(productoId, delta, tipo, referencia, usuarioId, fecha, null, null);
    }

    @Override
    public void moverExistencia(long productoId, long delta, TipoMovimiento tipo, String referencia,
                                int usuarioId, String fecha, Long costoUnitarioCentavos, Long proveedorId) {
        bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE productos SET existencia = existencia + ? WHERE id = ?")) {
                ps.setLong(1, delta);
                ps.setLong(2, productoId);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Producto inexistente: " + productoId);
                }
            }
            String sql = "INSERT INTO movimientos_inventario (producto_id, tipo, cantidad, referencia, usuario_id, fecha, "
                    + "costo_unitario_centavos, proveedor_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setLong(1, productoId);
                ps.setString(2, tipo.name());
                ps.setLong(3, delta);
                ps.setString(4, referencia);
                ps.setInt(5, usuarioId);
                ps.setString(6, fecha);
                ponerLargoONulo(ps, 7, costoUnitarioCentavos);
                ponerLargoONulo(ps, 8, proveedorId);
                return ps.executeUpdate();
            }
        });
    }

    // ---------- Administración (jefe) ----------

    @Override
    public Optional<Producto> buscarPorCodigoCualquiera(String codigoBarras) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT " + COLUMNAS + " FROM productos WHERE codigo_barras = ?")) {
                ps.setString(1, codigoBarras);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public List<Producto> listar(FiltroProductos filtro) {
        return bd.usar(c -> {
            StringBuilder sql = new StringBuilder("SELECT " + COLUMNAS + " FROM productos WHERE 1 = 1");
            List<Object> parametros = new ArrayList<>();
            String texto = filtro.texto() == null ? "" : filtro.texto().trim();
            if (!texto.isEmpty()) {
                sql.append(" AND ").append(COINCIDE_TEXTO);
                parametros.add(patronLike(texto));
                parametros.add(patronLike(texto));
            }
            if (filtro.categoriaId() != null) {
                sql.append(" AND categoria_id = ?");
                parametros.add(filtro.categoriaId());
            }
            if (!filtro.incluirInactivos()) {
                sql.append(" AND activo = 1");
            }
            if (filtro.soloStockBajo()) {
                sql.append(" AND stock_minimo > 0 AND existencia <= stock_minimo");
            }
            sql.append(" ORDER BY nombre COLLATE NOCASE");
            try (PreparedStatement ps = c.prepareStatement(sql.toString())) {
                for (int i = 0; i < parametros.size(); i++) {
                    ps.setObject(i + 1, parametros.get(i));
                }
                return lista(ps);
            }
        });
    }

    @Override
    public void actualizar(long id, DatosProducto d) {
        bd.usar(c -> {
            String sql = "UPDATE productos SET codigo_barras = ?, nombre = ?, categoria_id = ?, proveedor_id = ?, "
                    + "unidad = ?, precio_centavos = ?, costo_centavos = ?, stock_minimo = ?, es_alcohol = ? WHERE id = ?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, d.codigoBarras());
                ps.setString(2, d.nombre());
                ponerLargoONulo(ps, 3, d.categoriaId());
                ponerLargoONulo(ps, 4, d.proveedorId());
                ps.setString(5, d.unidad().name());
                ps.setLong(6, d.precioCentavos());
                ps.setLong(7, d.costoCentavos());
                ps.setLong(8, d.stockMinimo());
                ps.setInt(9, d.esAlcohol() ? 1 : 0);
                ps.setLong(10, id);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Producto inexistente: " + id);
                }
                return null;
            }
        });
    }

    @Override
    public void cambiarActivo(long id, boolean activo) {
        actualizarColumna("UPDATE productos SET activo = ? WHERE id = ?", activo ? 1 : 0, id);
    }

    @Override
    public void cambiarCosto(long id, long costoCentavos) {
        actualizarColumna("UPDATE productos SET costo_centavos = ? WHERE id = ?", costoCentavos, id);
    }

    @Override
    public boolean tieneMovimientos(long id) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT EXISTS (SELECT 1 FROM movimientos_inventario WHERE producto_id = ?)")) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getInt(1) == 1;
                }
            }
        });
    }

    @Override
    public List<Movimiento> movimientos(Long productoId, int limite) {
        return bd.usar(c -> {
            String sql = "SELECT m.id, m.producto_id, p.nombre AS producto, p.unidad, m.tipo, m.cantidad, m.referencia, "
                    + "u.nombre AS usuario, m.fecha, m.costo_unitario_centavos, pr.nombre AS proveedor "
                    + "FROM movimientos_inventario m "
                    + "JOIN productos p ON p.id = m.producto_id "
                    + "JOIN usuarios u ON u.id = m.usuario_id "
                    + "LEFT JOIN proveedores pr ON pr.id = m.proveedor_id "
                    + (productoId == null ? "" : "WHERE m.producto_id = ? ")
                    + "ORDER BY m.fecha DESC, m.id DESC LIMIT ?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                int i = 1;
                if (productoId != null) {
                    ps.setLong(i++, productoId);
                }
                ps.setInt(i, limite);
                try (ResultSet rs = ps.executeQuery()) {
                    List<Movimiento> lista = new ArrayList<>();
                    while (rs.next()) {
                        lista.add(new Movimiento(rs.getLong("id"), rs.getLong("producto_id"), rs.getString("producto"),
                                Unidad.valueOf(rs.getString("unidad")), TipoMovimiento.valueOf(rs.getString("tipo")),
                                rs.getLong("cantidad"), rs.getString("referencia"), rs.getString("usuario"),
                                rs.getString("fecha"), largoONulo(rs, "costo_unitario_centavos"),
                                rs.getString("proveedor")));
                    }
                    return lista;
                }
            }
        });
    }

    @Override
    public List<Producto> stockBajo() {
        return bd.usar(c -> {
            // Lo más urgente primero: la menor proporción de existencia contra el mínimo
            String sql = "SELECT " + COLUMNAS + " FROM productos WHERE activo = 1 AND stock_minimo > 0 "
                    + "AND existencia <= stock_minimo "
                    + "ORDER BY CAST(existencia AS REAL) / stock_minimo, nombre COLLATE NOCASE";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                return lista(ps);
            }
        });
    }

    private void actualizarColumna(String sql, long valor, long id) {
        bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setLong(1, valor);
                ps.setLong(2, id);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Producto inexistente: " + id);
                }
                return null;
            }
        });
    }

    private static List<Producto> lista(PreparedStatement ps) throws SQLException {
        try (ResultSet rs = ps.executeQuery()) {
            List<Producto> lista = new ArrayList<>();
            while (rs.next()) {
                lista.add(mapear(rs));
            }
            return lista;
        }
    }

    /** "%texto%" con % y _ escapados: el texto del usuario se busca literal. */
    private static String patronLike(String texto) {
        return "%" + texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    private static void ponerLargoONulo(PreparedStatement ps, int indice, Long valor) throws SQLException {
        if (valor == null) {
            ps.setNull(indice, Types.INTEGER);
        } else {
            ps.setLong(indice, valor);
        }
    }

    private static Long largoONulo(ResultSet rs, String columna) throws SQLException {
        long valor = rs.getLong(columna);
        return rs.wasNull() ? null : valor;
    }

    static Producto mapear(ResultSet rs) throws SQLException {
        return new Producto(
                rs.getLong("id"),
                rs.getString("codigo_barras"),
                rs.getString("nombre"),
                largoONulo(rs, "categoria_id"),
                largoONulo(rs, "proveedor_id"),
                Unidad.valueOf(rs.getString("unidad")),
                rs.getLong("precio_centavos"),
                rs.getLong("costo_centavos"),
                rs.getLong("existencia"),
                rs.getLong("stock_minimo"),
                rs.getInt("es_alcohol") == 1,
                rs.getInt("activo") == 1);
    }
}
