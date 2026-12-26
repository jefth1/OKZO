package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.Articulo;
import com.pos.core.model.Paquete;
import com.pos.core.model.Producto;
import com.pos.core.util.Codigos;
import com.pos.core.util.Textos;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** {@link PaqueteDAO} sobre SQLite. */
public class PaqueteDAOSQLite implements PaqueteDAO {

    private static final String CONSULTA =
            "SELECT id, producto_id, nombre, piezas, precio_centavos, codigo_barras FROM paquetes ";

    private final ConexionBD bd;

    public PaqueteDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @Override
    public List<Paquete> deProducto(long productoId) {
        return consultar(CONSULTA + "WHERE producto_id = ? ORDER BY piezas, id", productoId);
    }

    @Override
    public List<Paquete> todos() {
        return consultar(CONSULTA + "ORDER BY producto_id, piezas, id");
    }

    @Override
    public Optional<Paquete> buscar(long id) {
        return consultar(CONSULTA + "WHERE id = ?", id).stream().findFirst();
    }

    @Override
    public Optional<Paquete> buscarPorCodigo(String codigoBarras) {
        List<String> formas = Codigos.formas(codigoBarras);
        return consultar(CONSULTA + "WHERE codigo_barras IN (" + String.join(", ", Collections.nCopies(formas.size(), "?"))
                + ")", formas.toArray()).stream().min(Comparator.comparingInt(k -> formas.indexOf(k.codigoBarras())));
    }

    @Override
    public List<Articulo> buscarPorTexto(String texto) {
        String buscado = Textos.normalizar(texto);
        String codigo = Codigos.sinCeros(buscado);
        List<String> palabras = List.of(buscado.split("\\s+"));
        return bd.usar(c -> {
            String sql = "SELECT p.*, k.id AS k_id, k.nombre AS k_nombre, k.piezas AS k_piezas, k.precio_centavos AS k_precio, "
                    + "k.codigo_barras AS k_codigo FROM paquetes k JOIN productos p ON p.id = k.producto_id "
                    + "WHERE p.activo = 1 AND p.por_aprobar = 0 ORDER BY p.nombre_busqueda, p.id, k.piezas, k.id";
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
                List<Articulo> lista = new ArrayList<>();
                while (rs.next()) {
                    Producto p = ProductoDAOSQLite.mapear(rs);
                    Articulo a = new Articulo(p, new Paquete(rs.getLong("k_id"), p.id(), rs.getString("k_nombre"),
                            rs.getInt("k_piezas"), rs.getLong("k_precio"), rs.getString("k_codigo")));
                    String nombre = Textos.normalizar(a.nombre());
                    if (palabras.stream().allMatch(nombre::contains) || Textos.contiene(a.codigoBarras(), codigo)) {
                        lista.add(a);
                    }
                }
                return lista;
            }
        });
    }

    @Override
    public long insertar(Paquete p) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO paquetes (producto_id, nombre, piezas, "
                    + "precio_centavos, codigo_barras) VALUES (?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, p.productoId());
                ps.setString(2, p.nombre());
                ps.setInt(3, p.piezas());
                ps.setLong(4, p.precioCentavos());
                ps.setString(5, p.codigoBarras());
                ps.executeUpdate();
                try (ResultSet llaves = ps.getGeneratedKeys()) {
                    llaves.next();
                    return llaves.getLong(1);
                }
            }
        });
    }

    @Override
    public void actualizar(Paquete p) {
        escribir("UPDATE paquetes SET nombre = ?, piezas = ?, precio_centavos = ?, codigo_barras = ? WHERE id = ?",
                p.nombre(), p.piezas(), p.precioCentavos(), p.codigoBarras(), p.id());
    }

    @Override
    public void eliminar(long id) {
        escribir("DELETE FROM paquetes WHERE id = ?", id);
    }

    private void escribir(String sql, Object... parametros) {
        bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                poner(ps, parametros);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Paquete inexistente: " + parametros[parametros.length - 1]);
                }
                return null;
            }
        });
    }

    private List<Paquete> consultar(String sql, Object... parametros) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                poner(ps, parametros);
                try (ResultSet rs = ps.executeQuery()) {
                    List<Paquete> lista = new ArrayList<>();
                    while (rs.next()) {
                        lista.add(new Paquete(rs.getLong("id"), rs.getLong("producto_id"), rs.getString("nombre"),
                                rs.getInt("piezas"), rs.getLong("precio_centavos"), rs.getString("codigo_barras")));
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
}
