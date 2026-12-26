package com.pos.core.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.core.db.ConexionBD;
import com.pos.core.db.Migraciones;
import com.pos.core.model.Inventario.DatosProducto;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.util.Textos;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Búsqueda F2 (1.0.1 · G2d): filtra en SQLite sobre {@code nombre_busqueda}. */
class BusquedaProductosTest {

    @TempDir
    Path carpeta;

    private ConexionBD bd;
    private ProductoDAOSQLite productos;

    @BeforeEach
    void preparar() {
        bd = new ConexionBD(carpeta.resolve("busqueda.db"));
        Migraciones.aplicar(bd);
        productos = new ProductoDAOSQLite(bd);
    }

    private long alta(String codigo, String nombre) {
        return productos.insertar(new Producto(0, codigo, nombre, null, null, Unidad.PIEZA, 1000, 0, 0, 0, false, true));
    }

    private List<String> nombres(String texto) {
        return productos.buscarPorTexto(texto, 30).stream().map(Producto::nombre).toList();
    }

    @Test
    void sinAcentosNiMayusculasPorNombreOCodigoYEnOrden() {
        alta("7501001", "Café Águila 250 g");
        alta("7501002", "Jamón de pavo");
        alta("7501003", "aguacate hass");
        assertEquals(List.of("aguacate hass", "Café Águila 250 g"), nombres("agu"));
        assertEquals(List.of("Café Águila 250 g"), nombres("CAFÉ"));
        assertEquals(List.of("Jamón de pavo"), nombres("jamon"));
        assertEquals(List.of("Jamón de pavo"), nombres("1002"), "También por código");
    }

    /** El punto de venta anterior los guardó sin su cero; el lector sí lo manda (o al revés). */
    @Test
    void elMismoCodigoConSuCeroOSinEl() {
        long avena = alta("12345678905", "Avena en hojuelas 400 g");
        long arroz = alta("036000291452", "Arroz 1 kg");
        alta("5", "Chicle");
        for (String leido : List.of("12345678905", "012345678905", "0012345678905")) {
            assertEquals(avena, productos.buscarPorCodigo(leido).orElseThrow().id(), leido);
            assertEquals(List.of("Avena en hojuelas 400 g"), nombres(leido));
        }
        assertEquals(arroz, productos.buscarPorCodigoCualquiera("36000291452").orElseThrow().id());
        assertEquals(List.of("Arroz 1 kg"), nombres("36000291452"));
        assertTrue(productos.buscarPorCodigo("05").isEmpty(), "Teclear 05 no es pedir el 5");
        long tal = alta("012345678905", "Avena con cero");
        assertEquals(tal, productos.buscarPorCodigo("012345678905").orElseThrow().id(), "Si existe tal cual, es ese");
    }

    @Test
    void elPorcentajeYElGuionBajoSeBuscanLiterales() {
        alta(null, "Leche 100% entera");
        alta(null, "Leche deslactosada");
        alta(null, "Jabón_barra");
        alta(null, "Jabón líquido");
        assertEquals(List.of("Leche 100% entera"), nombres("100%"));
        assertEquals(List.of("Jabón_barra"), nombres("n_b"));
        assertEquals(List.of("Leche 100% entera"), nombres("%"), "Solo la que tiene el signo, no todas");
    }

    @Test
    void editarElNombreActualizaLaBusquedaYLosInactivosNoSalen() {
        long id = alta("1", "Refresco cola");
        alta("2", "Refresco naranja");
        Producto p = productos.buscarPorId(id).orElseThrow();
        DatosProducto d = DatosProducto.de(p);
        productos.actualizar(id, new DatosProducto(d.codigoBarras(), "Agua mineral", d.categoriaId(), d.proveedorId(),
                d.unidad(), d.precioCentavos(), d.costoCentavos(), d.stockMinimo(), d.esAlcohol()));
        assertEquals(List.of("Refresco naranja"), nombres("refresco"));
        assertEquals(List.of("Agua mineral"), nombres("mineral"));
        productos.cambiarActivo(id, false);
        assertEquals(List.of(), nombres("mineral"));
    }

    @Test
    void unaFilaDadaDeAltaPorFueraDeLaAppTambienSaleYSeRellenaAlArrancar() {
        alta("1", "Pan blanco");
        bd.usar(c -> c.createStatement().executeUpdate(
                "INSERT INTO productos (codigo_barras, nombre, unidad, precio_centavos) VALUES ('2', 'Pan integral', 'PIEZA', 3000)"));
        assertEquals(List.of("Pan blanco", "Pan integral"), nombres("pan"), "Sin nombre_busqueda, se compara en Java");
        assertEquals(List.of("Pan integral"), nombres("2"), "Y por código, sin repetirse");
        Migraciones.aplicar(bd); // el siguiente arranque la rellena
        assertEquals(0, contar("SELECT COUNT(*) FROM productos WHERE nombre_busqueda IS NULL"));
        assertEquals(List.of("Pan blanco", "Pan integral"), nombres("pan"));
    }

    @Test
    void conVeinteMilProductosEl95PorCientoDeLasBusquedasTardaMenosDe100Ms() {
        String[] palabras = {"leche", "café", "jamón", "refresco", "galletas", "jabón", "pan", "atún", "frijol", "arroz",
            "aceite", "azúcar", "sal", "huevo", "queso", "chile", "salsa", "papas", "dulce", "agua", "cerveza", "tortilla"};
        String[] marcas = {"La Costeña", "Lala", "Bimbo", "Herdez", "Nestlé", "Sabritas", "Gamesa", "Jumex", "Del Valle"};
        Random azar = new Random(7);
        bd.enTransaccion(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO productos (codigo_barras, nombre, unidad, "
                    + "precio_centavos, nombre_busqueda) VALUES (?, ?, 'PIEZA', 1000, ?)")) {
                for (int i = 0; i < 20_000; i++) {
                    String nombre = palabras[azar.nextInt(palabras.length)] + " " + marcas[azar.nextInt(marcas.length)]
                            + " " + (100 + azar.nextInt(900)) + " g";
                    ps.setString(1, "750" + (1_000_000 + i));
                    ps.setString(2, nombre);
                    ps.setString(3, Textos.normalizar(nombre));
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return null;
        });
        List<String> consultas = new ArrayList<>();
        for (String p : palabras) {
            consultas.add(p.substring(0, 2));
            consultas.add(p);
            consultas.add(p + " " + marcas[azar.nextInt(marcas.length)].substring(0, 3));
        }
        consultas.addAll(List.of("xyz", "zz", "7501000", "999", "costeña 5"));
        for (int i = 0; i < 5; i++) {
            productos.buscarPorTexto(consultas.get(i), 30); // calentar
        }
        long[] tiempos = new long[consultas.size() * 3];
        int k = 0;
        for (int vuelta = 0; vuelta < 3; vuelta++) {
            for (String q : consultas) {
                long antes = System.nanoTime();
                List<Producto> r = productos.buscarPorTexto(q, 30);
                tiempos[k++] = (System.nanoTime() - antes) / 1_000_000;
                assertTrue(r.size() <= 30);
            }
        }
        Arrays.sort(tiempos);
        long p95 = tiempos[(int) Math.ceil(tiempos.length * 0.95) - 1];
        // La meta es 100 ms en la computadora de la tienda; en CI (máquinas compartidas y lentas) se tolera más para
        // no dar falsos rojos: lo que se vigila ahí es que no se vuelva a cargar el catálogo entero
        long umbral = System.getenv("CI") == null ? 100 : 250;
        assertTrue(p95 < umbral, "p95 = " + p95 + " ms");
    }

    private int contar(String sql) {
        return bd.<Integer>usar(c -> {
            var rs = c.createStatement().executeQuery(sql);
            rs.next();
            return rs.getInt(1);
        });
    }
}
