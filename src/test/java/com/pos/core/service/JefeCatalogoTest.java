package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.CajaPrueba;
import com.pos.core.dao.ProductoDAO.TipoMovimiento;
import com.pos.core.model.Evento;
import com.pos.core.model.Inventario.CambioExistencia;
import com.pos.core.model.Inventario.Categoria;
import com.pos.core.model.Inventario.DatosProducto;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Inventario.MotivoAjuste;
import com.pos.core.model.Inventario.Movimiento;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.session.Sesion;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Catálogo e inventario del jefe (Módulo 3, sección C). */
class JefeCatalogoTest {

    private static final long PIEZA = Unidad.MIL;

    @TempDir
    Path carpeta;

    private CajaPrueba caja;

    @BeforeEach
    void preparar() {
        caja = new CajaPrueba(carpeta);
        Sesion.iniciar(caja.jefe, null);
    }

    @AfterEach
    void cerrarSesion() {
        Sesion.cerrar();
    }

    private static DatosProducto galletas(String codigo) {
        return new DatosProducto(codigo, "  Galletas   de avena ", null, null, Unidad.PIEZA, 1800, 1200, 5 * PIEZA, false);
    }

    private long entero(String consulta) {
        return caja.datos.bd.usar(c -> {
            try (ResultSet rs = c.createStatement().executeQuery(consulta)) {
                rs.next();
                return rs.getLong(1);
            }
        });
    }

    private long proveedor(String nombre, boolean activo) {
        caja.datos.bd.usar(c -> c.createStatement().executeUpdate(
                "INSERT INTO proveedores (nombre, activo) VALUES ('" + nombre + "', " + (activo ? 1 : 0) + ")"));
        return entero("SELECT id FROM proveedores WHERE nombre = '" + nombre + "'");
    }

    private String ultimoEvento() {
        return caja.datos.bitacora.ultimos(1).get(0).evento().name();
    }

    // ---------- Productos ----------

    @Test
    void altaConExistenciaInicialDejaUnaEntradaConSuCosto() {
        Producto p = caja.productosJefe.crear(galletas("7502000000001"), 24 * PIEZA);
        assertEquals("Galletas de avena", p.nombre(), "Nombre limpio de espacios");
        assertEquals(24 * PIEZA, p.existencia());
        assertTrue(p.activo());
        List<Movimiento> historial = caja.inventario.historial(p.id(), 10);
        assertEquals(1, historial.size());
        assertEquals(TipoMovimiento.ENTRADA, historial.get(0).tipo());
        assertEquals(1200L, historial.get(0).costoUnitario());
        assertEquals("ALTA_PRODUCTO", ultimoEvento());
    }

    @Test
    void altaSinExistenciaNoDejaMovimientosYSinCodigoQuedaNulo() {
        Producto p = caja.productosJefe.crear(galletas("   "), 0);
        assertNull(p.codigoBarras());
        assertTrue(caja.inventario.historial(p.id(), 10).isEmpty());
    }

    @Test
    void elCodigoEsUnicoTambienContraProductosDesactivados() {
        ValidacionException activo = assertThrows(ValidacionException.class,
                () -> caja.productosJefe.crear(galletas(caja.leche.codigoBarras()), 0));
        assertTrue(activo.getMessage().contains("Leche entera"), activo.getMessage());
        caja.productosJefe.cambiarActivo(caja.leche.id(), false);
        ValidacionException desactivado = assertThrows(ValidacionException.class,
                () -> caja.productosJefe.crear(galletas(caja.leche.codigoBarras()), 0));
        assertTrue(desactivado.getMessage().contains("reactívalo"), desactivado.getMessage());
    }

    @Test
    void validaLoCapturadoConMensajesClaros() {
        assertThrows(ValidacionException.class, () -> caja.productosJefe.crear(
                new DatosProducto(null, "  ", null, null, Unidad.PIEZA, 1000, 0, 0, false), 0));
        assertThrows(ValidacionException.class, () -> caja.productosJefe.crear(
                new DatosProducto(null, "Pan", null, null, Unidad.PIEZA, 0, 0, 0, false), 0));
        assertThrows(ValidacionException.class, () -> caja.productosJefe.crear(
                new DatosProducto("75 01", "Pan", null, null, Unidad.PIEZA, 1000, 0, 0, false), 0));
        assertThrows(ValidacionException.class, () -> caja.productosJefe.crear(
                new DatosProducto(null, "Pan", null, null, null, 1000, 0, 0, false), 0));
        assertThrows(ValidacionException.class, () -> caja.productosJefe.crear(
                new DatosProducto(null, "Pan", null, null, Unidad.PIEZA, 1000, -1, 0, false), 0));
        ValidacionException fraccion = assertThrows(ValidacionException.class,
                () -> caja.productosJefe.crear(galletas(null), 1500));
        assertTrue(fraccion.getMessage().contains("piezas completas"), fraccion.getMessage());
        assertThrows(ValidacionException.class, () -> caja.productosJefe.crear(
                new DatosProducto(null, "Pan", null, null, Unidad.PIEZA, 1000, 0, -PIEZA, false), 0));
        assertEquals(0, entero("SELECT COUNT(*) FROM productos WHERE nombre = 'Pan'"), "Nada se guardó");
    }

    @Test
    void elCambioDePrecioQuedaEnLaBitacoraYLosDemasCambiosNo() {
        Producto leche = caja.leche;
        DatosProducto mismoPrecio = new DatosProducto(leche.codigoBarras(), "Leche entera 1 litro", null, null,
                Unidad.PIEZA, leche.precioCentavos(), leche.costoCentavos(), 10 * PIEZA, false);
        long antes = entero("SELECT COUNT(*) FROM bitacora WHERE evento = 'CAMBIO_PRECIO'");
        caja.productosJefe.editar(leche.id(), mismoPrecio);
        assertEquals(antes, entero("SELECT COUNT(*) FROM bitacora WHERE evento = 'CAMBIO_PRECIO'"));

        Producto editada = caja.productosJefe.editar(leche.id(), new DatosProducto(leche.codigoBarras(),
                "Leche entera 1 litro", null, null, Unidad.PIEZA, 3100, leche.costoCentavos(), 10 * PIEZA, false));
        assertEquals(3100, editada.precioCentavos());
        assertEquals(leche.existencia(), editada.existencia(), "Editar no toca la existencia");
        var registro = caja.datos.bitacora.ultimos(1).get(0);
        assertEquals(Evento.CAMBIO_PRECIO, registro.evento());
        assertEquals("Leche entera 1 litro: $29.50 → $31.00", registro.detalle());
    }

    @Test
    void laUnidadNoCambiaDespuesDelPrimerMovimiento() {
        DatosProducto aKilo = new DatosProducto(caja.leche.codigoBarras(), caja.leche.nombre(), null, null, Unidad.KG,
                caja.leche.precioCentavos(), 0, 0, false);
        assertTrue(caja.productosJefe.unidadFija(caja.leche.id()));
        assertThrows(ValidacionException.class, () -> caja.productosJefe.editar(caja.leche.id(), aKilo));

        Producto nuevo = caja.productosJefe.crear(galletas(null), 0);
        assertFalse(caja.productosJefe.unidadFija(nuevo.id()));
        Producto granel = caja.productosJefe.editar(nuevo.id(), new DatosProducto(null, "Avena a granel", null, null,
                Unidad.KG, 4500, 0, 0, false));
        assertEquals(Unidad.KG, granel.unidad());
    }

    @Test
    void unCajeroNoPuedeAdministrarElCatalogo() {
        Sesion.iniciar(caja.ana, null);
        assertThrows(ValidacionException.class, () -> caja.productosJefe.listar(FiltroProductos.TODOS));
        assertThrows(ValidacionException.class, () -> caja.productosJefe.crear(galletas(null), 0));
        assertThrows(ValidacionException.class, () -> caja.categorias.crear("Botanas"));
        assertThrows(ValidacionException.class,
                () -> caja.inventario.ajustar(caja.leche.id(), MotivoAjuste.MERMA, PIEZA, ""));
    }

    @Test
    void desactivarQuitaElProductoDeCajaYConservaSuHistorial() {
        caja.productosJefe.cambiarActivo(caja.leche.id(), false);
        assertEquals("PRODUCTO_DESACTIVADO", ultimoEvento());
        assertThrows(ValidacionException.class, () -> caja.catalogo.porCodigo(caja.leche.codigoBarras()));
        assertFalse(caja.inventario.historial(caja.leche.id(), 10).isEmpty());
        assertFalse(caja.productosJefe.listar(FiltroProductos.TODOS).stream().anyMatch(p -> p.id() == caja.leche.id()));
        assertTrue(caja.productosJefe.listar(new FiltroProductos("leche", null, true, false)).stream()
                .anyMatch(p -> p.id() == caja.leche.id()), "Con «incluir desactivados» sí aparece");
        caja.productosJefe.cambiarActivo(caja.leche.id(), true);
        assertEquals(caja.leche.id(), caja.catalogo.porCodigo(caja.leche.codigoBarras()).id());
    }

    @Test
    void laBusquedaDelJefeEsLiteralYFiltraPorCategoria() {
        Categoria lacteos = caja.categorias.crear("Lácteos");
        caja.productosJefe.crear(new DatosProducto(null, "Yogur 100% natural", lacteos.id(), null, Unidad.PIEZA,
                1500, 0, 0, false), 0);
        assertEquals(1, caja.productosJefe.listar(new FiltroProductos("100%", null, false, false)).size());
        assertEquals(1, caja.productosJefe.listar(new FiltroProductos("", lacteos.id(), false, false)).size());
        assertEquals(0, caja.productosJefe.listar(new FiltroProductos("_", null, false, false)).size(),
                "El guion bajo se busca literal");
    }

    // ---------- Categorías ----------

    @Test
    void lasCategoriasNoSeRepitenNiConOtrasMayusculas() {
        caja.categorias.crear("  Lácteos ");
        assertThrows(ValidacionException.class, () -> caja.categorias.crear("lácteos"));
        Categoria botanas = caja.categorias.crear("Botanas");
        assertThrows(ValidacionException.class, () -> caja.categorias.renombrar(botanas.id(), "LÁCTEOS"));
        assertEquals("Papitas y botanas", caja.categorias.renombrar(botanas.id(), "Papitas y botanas").nombre());
        assertThrows(ValidacionException.class, () -> caja.categorias.crear(" "));
    }

    @Test
    void unaCategoriaDesactivadaNoSeOfreceParaNuevosPeroSeConserva() {
        Categoria lacteos = caja.categorias.crear("Lácteos");
        Producto yogur = caja.productosJefe.crear(new DatosProducto(null, "Yogur", lacteos.id(), null, Unidad.PIEZA,
                1500, 0, 0, false), 0);
        caja.categorias.cambiarActiva(lacteos.id(), false);
        assertEquals(1, caja.categorias.productosActivos(lacteos.id()));
        assertFalse(caja.categorias.listar(false).stream().anyMatch(c -> c.id() == lacteos.id()));
        assertThrows(ValidacionException.class, () -> caja.productosJefe.crear(new DatosProducto(null, "Crema",
                lacteos.id(), null, Unidad.PIEZA, 2000, 0, 0, false), 0));
        // El yogur conserva su categoría al editarse
        Producto editado = caja.productosJefe.editar(yogur.id(), new DatosProducto(null, "Yogur natural", lacteos.id(),
                null, Unidad.PIEZA, 1600, 0, 0, false));
        assertEquals(lacteos.id(), editado.categoriaId());
        ValidacionException duplicada = assertThrows(ValidacionException.class, () -> caja.categorias.crear("Lácteos"));
        assertTrue(duplicada.getMessage().contains("reactívala"), duplicada.getMessage());
    }

    // ---------- Inventario ----------

    @Test
    void laEntradaSumaActualizaElCostoYGuardaElProveedor() {
        long lala = proveedor("Lácteos del Golfo", true);
        CambioExistencia cambio = caja.inventario.entrada(caja.leche.id(), 12 * PIEZA, 1500L, lala, " factura 123 ");
        assertEquals(20 * PIEZA, cambio.antes());
        assertEquals(32 * PIEZA, cambio.despues());
        Producto leche = caja.productos.buscarPorId(caja.leche.id()).orElseThrow();
        assertEquals(32 * PIEZA, leche.existencia());
        assertEquals(1500, leche.costoCentavos(), "Último costo");
        Movimiento m = caja.inventario.historial(caja.leche.id(), 1).get(0);
        assertEquals("Entrada de Lácteos del Golfo: factura 123", m.referencia());
        assertEquals("Lácteos del Golfo", m.proveedor());
        assertEquals(1500L, m.costoUnitario());

        // Sin costo: la existencia sube y el costo del producto no cambia
        caja.inventario.entrada(caja.leche.id(), PIEZA, null, null, "");
        assertEquals(1500, caja.productos.buscarPorId(caja.leche.id()).orElseThrow().costoCentavos());
    }

    @Test
    void laEntradaRechazaDesactivadosProveedoresInactivosYCantidadesInvalidas() {
        long inactivo = proveedor("Viejo proveedor", false);
        assertThrows(ValidacionException.class,
                () -> caja.inventario.entrada(caja.leche.id(), PIEZA, null, inactivo, ""));
        assertThrows(ValidacionException.class, () -> caja.inventario.entrada(caja.leche.id(), 0, null, null, ""));
        assertThrows(ValidacionException.class, () -> caja.inventario.entrada(caja.leche.id(), 500, null, null, ""));
        assertThrows(ValidacionException.class, () -> caja.inventario.entrada(caja.leche.id(), PIEZA, -1L, null, ""));
        caja.productosJefe.cambiarActivo(caja.leche.id(), false);
        assertThrows(ValidacionException.class, () -> caja.inventario.entrada(caja.leche.id(), PIEZA, null, null, ""));
        assertEquals(20 * PIEZA, caja.existencia(caja.leche), "Nada cambió");
    }

    @Test
    void mermaYConteoAjustanLaExistenciaYQuedanEnLaBitacora() {
        CambioExistencia merma = caja.inventario.ajustar(caja.leche.id(), MotivoAjuste.MERMA, 2 * PIEZA, "caducadas");
        assertEquals(18 * PIEZA, merma.despues());
        var registro = caja.datos.bitacora.ultimos(1).get(0);
        assertEquals(Evento.AJUSTE_INVENTARIO, registro.evento());
        assertEquals("Leche entera 1 L: -2 (Merma: caducadas); existencia 20 → 18", registro.detalle());

        assertThrows(ValidacionException.class,
                () -> caja.inventario.ajustar(caja.leche.id(), MotivoAjuste.CONTEO, 18 * PIEZA, ""), "Ya es 18");
        CambioExistencia conteo = caja.inventario.ajustar(caja.leche.id(), MotivoAjuste.CONTEO, 25 * PIEZA, "");
        assertEquals(25 * PIEZA, conteo.despues());
        assertEquals(TipoMovimiento.AJUSTE, caja.inventario.historial(caja.leche.id(), 1).get(0).tipo());
        assertEquals(7 * PIEZA, caja.inventario.historial(caja.leche.id(), 1).get(0).cantidad());

        // Granel: kilos con gramos; el conteo puede dejarlo en cero
        caja.inventario.ajustar(caja.queso.id(), MotivoAjuste.CONTEO, 1250, "");
        assertEquals(1250, caja.existencia(caja.queso));
        caja.inventario.ajustar(caja.queso.id(), MotivoAjuste.CONTEO, 0, "se terminó");
        assertEquals(0, caja.existencia(caja.queso));

        assertThrows(ValidacionException.class,
                () -> caja.inventario.ajustar(caja.leche.id(), MotivoAjuste.MERMA, 0, ""));
        assertThrows(ValidacionException.class,
                () -> caja.inventario.ajustar(caja.leche.id(), MotivoAjuste.CONTEO, 2500, ""), "Piezas completas");
        assertThrows(ValidacionException.class, () -> caja.inventario.ajustar(caja.leche.id(), null, PIEZA, ""));
    }

    @Test
    void elStockBajoMuestraPrimeroLoMasUrgente() {
        // leche 20 (mín 25: 80 %), cerveza 48 (mín 60: 80 %… se desempata por nombre), queso 5 kg (mín 10: 50 %)
        caja.productosJefe.editar(caja.leche.id(), new DatosProducto(caja.leche.codigoBarras(), caja.leche.nombre(),
                null, null, Unidad.PIEZA, caja.leche.precioCentavos(), 0, 25 * PIEZA, false));
        caja.productosJefe.editar(caja.queso.id(), new DatosProducto(null, caja.queso.nombre(), null, null, Unidad.KG,
                caja.queso.precioCentavos(), 0, 10 * PIEZA, false));
        List<Producto> bajo = caja.inventario.stockBajo();
        assertEquals(List.of("Queso fresco", "Leche entera 1 L"), bajo.stream().map(Producto::nombre).toList());
        assertEquals(2, caja.productosJefe.listar(new FiltroProductos("", null, false, true)).size());
    }

    @Test
    void elHistorialVaDelMasRecienteAlMasAntiguoYRespetaElLimite() {
        caja.inventario.entrada(caja.leche.id(), PIEZA, null, null, "primera");
        caja.reloj.avanzar(java.time.Duration.ofMinutes(5));
        caja.inventario.entrada(caja.leche.id(), PIEZA, null, null, "segunda");
        List<Movimiento> dos = caja.inventario.historial(caja.leche.id(), 2);
        assertEquals(List.of("Entrada: segunda", "Entrada: primera"), dos.stream().map(Movimiento::referencia).toList());
        assertEquals("Don Beto", dos.get(0).usuario());
        assertTrue(caja.inventario.historial(null, 100).size() >= 5, "Todos los productos");
    }
}
