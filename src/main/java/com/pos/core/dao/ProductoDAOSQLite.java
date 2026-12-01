package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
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
            // Se escapan % y _ para que el texto del usuario se busque literal
            String patron = "%" + texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            String sql = "SELECT " + COLUMNAS + " FROM productos WHERE activo = 1 AND "
                    + "(nombre LIKE ? ESCAPE '\\' OR codigo_barras LIKE ? ESCAPE '\\') "
                    + "ORDER BY nombre COLLATE NOCASE LIMIT ?";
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
        bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE productos SET existencia = existencia + ? WHERE id = ?")) {
                ps.setLong(1, delta);
                ps.setLong(2, productoId);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Producto inexistente: " + productoId);
                }
            }
            String sql = "INSERT INTO movimientos_inventario (producto_id, tipo, cantidad, referencia, usuario_id, fecha) "
                    + "VALUES (?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setLong(1, productoId);
                ps.setString(2, tipo.name());
                ps.setLong(3, delta);
                ps.setString(4, referencia);
                ps.setInt(5, usuarioId);
                ps.setString(6, fecha);
                return ps.executeUpdate();
            }
        });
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
