package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.Inventario.DatosProducto;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Inventario.Movimiento;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.util.Codigos;
import com.pos.core.util.Textos;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Implementación SQLite de {@link ProductoDAO}. */
public class ProductoDAOSQLite implements ProductoDAO {

    /** También las usa {@link CompraDAOSQLite}. */
    static final String COLUMNAS = "id, codigo_barras, nombre, categoria_id, proveedor_id, unidad, "
            + "precio_centavos, costo_centavos, existencia, stock_minimo, es_alcohol, activo, por_aprobar, "
            + "precio_mayoreo_centavos";

    /**
     * Hay que resurtir: agotado o en negativo (aunque no tenga mínimo), o en su mínimo o por debajo; nunca uno por
     * aprobar. Misma regla que {@link Producto#requiereResurtir()}.
     */
    private static final String REQUIERE_RESURTIR =
            "(por_aprobar = 0 AND (existencia <= 0 OR (stock_minimo > 0 AND existencia <= stock_minimo)))";

    private final ConexionBD bd;

    public ProductoDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @Override
    public Optional<Producto> buscarPorCodigo(String codigoBarras) {
        return conCodigo(codigoBarras, " AND activo = 1");
    }

    /** El que lo tiene tal cual; si nadie, el que lo tiene con más o menos ceros a la izquierda ({@link Codigos}). */
    private Optional<Producto> conCodigo(String codigo, String ademas) {
        List<String> formas = Codigos.formas(codigo);
        return bd.usar(c -> {
            String sql = "SELECT " + COLUMNAS + " FROM productos WHERE codigo_barras IN ("
                    + String.join(", ", Collections.nCopies(formas.size(), "?")) + ")" + ademas;
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (int i = 0; i < formas.size(); i++) {
                    ps.setString(i + 1, formas.get(i));
                }
                return lista(ps).stream().min(Comparator.comparingInt(p -> formas.indexOf(p.codigoBarras())));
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
        // El filtro corre en SQLite sobre nombre_busqueda (sin acentos ni mayúsculas, escrito por este DAO): "cafe"
        // encuentra "Café" sin cargar el catálogo entero. Una fila sin nombre_busqueda (dada de alta por fuera de la
        // app, antes del siguiente arranque) se compara en Java para no dejarla fuera.
        String buscado = Textos.normalizar(texto);
        String patron = "%" + escaparLike(buscado) + "%";
        return bd.usar(c -> {
            List<Producto> encontrados = new ArrayList<>();
            String sql = "SELECT " + COLUMNAS + " FROM productos WHERE activo = 1 AND por_aprobar = 0"
                    + " AND comun = 0 AND nombre_busqueda IS NOT NULL"
                    + " AND (nombre_busqueda LIKE ? ESCAPE '\\' OR lower(codigo_barras) LIKE ? ESCAPE '\\')"
                    + " ORDER BY nombre_busqueda, id LIMIT ?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, patron);
                ps.setString(2, "%" + escaparLike(Codigos.sinCeros(buscado)) + "%");
                ps.setInt(3, limite);
                encontrados.addAll(lista(ps));
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT " + COLUMNAS + " FROM productos WHERE activo = 1 AND por_aprobar = 0"
                            + " AND nombre_busqueda IS NULL")) {
                encontrados.addAll(filtrarPorTexto(lista(ps), texto, Set.of()));
            }
            return ordenar(encontrados).stream().limit(limite).toList();
        });
    }

    /** El texto buscado se toma literal: % y _ no son comodines. */
    private static String escaparLike(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** Por nombre sin que mayúsculas ni acentos cambien el orden ("Águila" junto a "aguacate", no al final). */
    private static List<Producto> ordenar(List<Producto> productos) {
        return productos.stream()
                .sorted(Comparator.comparing((Producto p) -> Textos.normalizar(p.nombre())).thenComparing(Producto::id))
                .toList();
    }

    /** Productos cuyo nombre o código contiene el texto, sin distinguir mayúsculas ni acentos, y los de {@code ademas}. */
    private static List<Producto> filtrarPorTexto(List<Producto> productos, String texto, Set<Long> ademas) {
        String buscado = Textos.normalizar(texto);
        if (buscado.isEmpty()) {
            return productos;
        }
        return productos.stream()
                .filter(p -> Textos.contiene(p.nombre(), buscado)
                        || Textos.contiene(p.codigoBarras(), Codigos.sinCeros(buscado)) || ademas.contains(p.id()))
                .toList();
    }

    @Override
    public long insertar(Producto p) {
        if (p.existencia() != 0) {
            throw new IllegalArgumentException("La existencia inicial se registra como ENTRADA con moverExistencia");
        }
        return bd.usar(c -> {
            String sql = "INSERT INTO productos (codigo_barras, nombre, categoria_id, proveedor_id, unidad, "
                    + "precio_centavos, costo_centavos, existencia, stock_minimo, es_alcohol, activo, nombre_busqueda, "
                    + "por_aprobar, precio_mayoreo_centavos) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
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
                ps.setString(12, Textos.normalizar(p.nombre()));
                ps.setInt(13, p.porAprobar() ? 1 : 0);
                ponerLargoONulo(ps, 14, p.mayoreoCentavos());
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
        moverExistencia(productoId, delta, tipo, referencia, usuarioId, fecha, costoUnitarioCentavos, proveedorId, null, null);
    }

    @Override
    public void moverExistencia(long productoId, long delta, TipoMovimiento tipo, String referencia,
                                int usuarioId, String fecha, Long costoUnitarioCentavos, Long proveedorId,
                                Long importeCompraCentavos, Long compraId) {
        if (esComun(productoId)) {
            return; // no está en el catálogo: no hay existencia que mover
        }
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
                    + "costo_unitario_centavos, proveedor_id, importe_compra_centavos, compra_id) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setLong(1, productoId);
                ps.setString(2, tipo.name());
                ps.setLong(3, delta);
                ps.setString(4, referencia);
                ps.setInt(5, usuarioId);
                ps.setString(6, fecha);
                ponerLargoONulo(ps, 7, costoUnitarioCentavos);
                ponerLargoONulo(ps, 8, proveedorId);
                ponerLargoONulo(ps, 9, importeCompraCentavos);
                ponerLargoONulo(ps, 10, compraId);
                return ps.executeUpdate();
            }
        });
    }

    // ---------- Administración (jefe) ----------

    @Override
    public Optional<Producto> buscarPorCodigoCualquiera(String codigoBarras) {
        return conCodigo(codigoBarras, "");
    }

    @Override
    public List<Producto> conNombre(String nombre) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT " + COLUMNAS
                    + " FROM productos WHERE nombre_busqueda = ? AND comun = 0 ORDER BY activo DESC, id")) {
                ps.setString(1, Textos.normalizar(nombre));
                return lista(ps);
            }
        });
    }

    @Override
    public List<Producto> listar(FiltroProductos filtro) {
        return bd.usar(c -> {
            StringBuilder sql = new StringBuilder("SELECT " + COLUMNAS + " FROM productos WHERE comun = 0");
            if (filtro.categoriaId() != null) {
                sql.append(" AND categoria_id = ?");
            }
            if (!filtro.incluirInactivos()) {
                sql.append(" AND activo = 1");
            }
            if (filtro.soloStockBajo()) {
                sql.append(" AND ").append(REQUIERE_RESURTIR);
            }
            sql.append(" ORDER BY nombre COLLATE NOCASE");
            try (PreparedStatement ps = c.prepareStatement(sql.toString())) {
                if (filtro.categoriaId() != null) {
                    ps.setLong(1, filtro.categoriaId());
                }
                // El texto se filtra en Java: sin mayúsculas ni acentos
                return ordenar(filtrarPorTexto(lista(ps), filtro.texto(), conPaquete(c, filtro.texto())));
            }
        });
    }

    /** Los que tienen un paquete cuyo código contiene el texto: escanear el six encuentra su producto, como en Caja. */
    private static Set<Long> conPaquete(Connection c, String texto) throws SQLException {
        Set<Long> ids = new HashSet<>();
        String buscado = Codigos.sinCeros(Textos.normalizar(texto));
        if (!buscado.isEmpty()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT producto_id FROM paquetes WHERE lower(codigo_barras) LIKE ? ESCAPE '\\'")) {
                ps.setString(1, "%" + escaparLike(buscado) + "%");
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ids.add(rs.getLong(1));
                    }
                }
            }
        }
        return ids;
    }

    @Override
    public void actualizar(long id, DatosProducto d) {
        bd.usar(c -> {
            String sql = "UPDATE productos SET codigo_barras = ?, nombre = ?, categoria_id = ?, proveedor_id = ?, "
                    + "unidad = ?, precio_centavos = ?, costo_centavos = ?, stock_minimo = ?, es_alcohol = ?, "
                    + "nombre_busqueda = ?, precio_mayoreo_centavos = ? WHERE id = ?";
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
                ps.setString(10, Textos.normalizar(d.nombre()));
                ponerLargoONulo(ps, 11, d.mayoreoCentavos());
                ps.setLong(12, id);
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
    public Long ultimoMovimientoId(long productoId) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT MAX(id) AS ultimo FROM movimientos_inventario WHERE producto_id = ?")) {
                ps.setLong(1, productoId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return largoONulo(rs, "ultimo");
                }
            }
        });
    }

    @Override
    public boolean enVentasAbiertas(long id) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT EXISTS (SELECT 1 FROM venta_lineas l "
                    + "JOIN ventas v ON v.id = l.venta_id WHERE l.producto_id = ? AND v.estado IN ('PAUSADA', 'REANUDADA'))")) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getInt(1) == 1;
                }
            }
        });
    }

    @Override
    public List<Movimiento> movimientos(Long productoId, int limite, Movimiento anteriorA) {
        return bd.usar(c -> {
            // Páginas por cursor (fecha, id): "cargar anteriores" sigue donde terminó la página previa
            String sql = "SELECT m.id, m.producto_id, p.nombre AS producto, p.unidad, m.tipo, m.cantidad, m.referencia, "
                    + "u.nombre AS usuario, m.fecha, m.costo_unitario_centavos, pr.nombre AS proveedor "
                    + "FROM movimientos_inventario m "
                    + "JOIN productos p ON p.id = m.producto_id "
                    + "JOIN usuarios u ON u.id = m.usuario_id "
                    + "LEFT JOIN proveedores pr ON pr.id = m.proveedor_id WHERE 1 = 1 "
                    + (productoId == null ? "" : "AND m.producto_id = ? ")
                    + (anteriorA == null ? "" : "AND (m.fecha < ? OR (m.fecha = ? AND m.id < ?)) ")
                    + "ORDER BY m.fecha DESC, m.id DESC LIMIT ?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                int i = 1;
                if (productoId != null) {
                    ps.setLong(i++, productoId);
                }
                if (anteriorA != null) {
                    ps.setString(i++, anteriorA.fecha());
                    ps.setString(i++, anteriorA.fecha());
                    ps.setLong(i++, anteriorA.id());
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
            // Lo más urgente primero: los negativos, los agotados y luego la menor proporción contra el mínimo
            String sql = "SELECT " + COLUMNAS + " FROM productos WHERE activo = 1 AND comun = 0 AND " + REQUIERE_RESURTIR
                    + " ORDER BY CASE WHEN existencia < 0 THEN 0 WHEN existencia = 0 THEN 1 ELSE 2 END, "
                    + "CAST(existencia AS REAL) / NULLIF(stock_minimo, 0), nombre COLLATE NOCASE";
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
                rs.getInt("activo") == 1,
                rs.getInt("por_aprobar") == 1,
                largoONulo(rs, "precio_mayoreo_centavos"));
    }

    @Override
    public void guardarAltaPendiente(com.pos.core.model.Inventario.AltaPendiente alta) {
        bd.usar(c -> {
            try (PreparedStatement marca = c.prepareStatement("UPDATE productos SET por_aprobar = 1 WHERE id = ?");
                 PreparedStatement ps = c.prepareStatement("INSERT INTO altas_pendientes (producto_id, usuario_id, "
                         + "fecha, unidad, cantidad, costo_unitario_centavos, proveedor_id) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                marca.setLong(1, alta.productoId());
                marca.executeUpdate();
                ps.setLong(1, alta.productoId());
                ps.setLong(2, alta.usuarioId());
                ps.setString(3, alta.fecha());
                ps.setString(4, alta.unidad().name());
                ps.setLong(5, alta.cantidad());
                ponerLargoONulo(ps, 6, alta.costoUnitarioCentavos());
                ponerLargoONulo(ps, 7, alta.proveedorId());
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public Optional<com.pos.core.model.Inventario.AltaPendiente> altaPendiente(long productoId) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT a.producto_id, a.usuario_id, u.nombre, a.fecha, "
                    + "a.unidad, a.cantidad, a.costo_unitario_centavos, a.proveedor_id FROM altas_pendientes a "
                    + "JOIN usuarios u ON u.id = a.usuario_id JOIN productos p ON p.id = a.producto_id "
                    + "WHERE a.producto_id = ? AND p.por_aprobar = 1")) {
                ps.setLong(1, productoId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    return Optional.of(new com.pos.core.model.Inventario.AltaPendiente(rs.getLong(1), rs.getInt(2),
                            rs.getString(3), rs.getString(4), Unidad.valueOf(rs.getString(5)), rs.getLong(6),
                            largoONulo(rs, "costo_unitario_centavos"), largoONulo(rs, "proveedor_id")));
                }
            }
        });
    }

    @Override
    public void aprobar(long productoId) {
        bd.usar(c -> {
            try (PreparedStatement borrar = c.prepareStatement("DELETE FROM altas_pendientes WHERE producto_id = ?");
                 PreparedStatement marca = c.prepareStatement("UPDATE productos SET por_aprobar = 0 WHERE id = ?")) {
                borrar.setLong(1, productoId);
                borrar.executeUpdate();
                marca.setLong(1, productoId);
                marca.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public int contarPorAprobar() {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT COUNT(*) FROM productos WHERE por_aprobar = 1 AND activo = 1");
                 ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        });
    }

    @Override
    public long articuloComun() {
        return bd.usar(c -> {
            try (Statement s = c.createStatement()) {
                try (ResultSet rs = s.executeQuery("SELECT id FROM productos WHERE comun = 1 ORDER BY id LIMIT 1")) {
                    if (rs.next()) {
                        return rs.getLong(1);
                    }
                }
                s.executeUpdate("INSERT INTO productos (nombre, unidad, precio_centavos, nombre_busqueda, comun) "
                        + "VALUES ('Artículo común', 'PIEZA', 0, 'articulo comun', 1)", Statement.RETURN_GENERATED_KEYS);
                try (ResultSet llaves = s.getGeneratedKeys()) {
                    llaves.next();
                    return llaves.getLong(1);
                }
            }
        });
    }

    @Override
    public boolean esComun(long id) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM productos WHERE id = ? AND comun = 1")) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        });
    }
}
