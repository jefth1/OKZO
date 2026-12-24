package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.CajaPrueba;
import com.pos.core.dao.ProductoDAO.TipoMovimiento;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Evento;
import com.pos.core.model.Inventario.CambioExistencia;
import com.pos.core.model.Inventario.Categoria;
import com.pos.core.model.Inventario.DatosProducto;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Inventario.MotivoAjuste;
import com.pos.core.model.Inventario.Movimiento;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.service.InventarioService.InventarioDesactualizadoException;
import com.pos.core.service.ProductoService.ProductoDesactualizadoException;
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

    private Producto vigente(Producto p) {
        return caja.productos.buscarPorId(p.id()).orElseThrow();
    }

    /** Edita como el formulario: con los datos vigentes como "original". */
    private Producto editar(Producto p, DatosProducto nuevos) {
        return caja.productosJefe.editar(p.id(), DatosProducto.de(vigente(p)), nuevos);
    }

    /** Ajusta como el diálogo: con la unidad y la referencia (existencia y último movimiento) vigentes. */
    private CambioExistencia ajustar(Producto p, MotivoAjuste motivo, long valor, String nota) {
        return caja.inventario.ajustar(p.id(), vigente(p).unidad(), motivo, valor, caja.inventario.referencia(p.id()), nota);
    }

    /** Caja vende {@code piezas} piezas del producto (con la sesión de Ana) y vuelve a la del jefe. */
    private void vender(Producto p, long piezas) {
        Sesion.iniciar(caja.ana, null);
        if (caja.turnos.abierto().isEmpty()) {
            caja.abrirCaja(50_000);
        }
        Ticket t = new Ticket();
        caja.ventas.agregar(t, p, piezas * PIEZA);
        caja.ventas.cobrar(t, List.of(new Pago(MetodoPago.EFECTIVO, t.totalCentavos(), "")));
        Sesion.iniciar(caja.jefe, null);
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
        List<Movimiento> historial = caja.inventario.historial(p.id(), 10, null);
        assertEquals(1, historial.size());
        assertEquals(TipoMovimiento.ENTRADA, historial.get(0).tipo());
        assertEquals(1200L, historial.get(0).costoUnitario());
        assertEquals("ALTA_PRODUCTO", ultimoEvento());
    }

    @Test
    void altaSinExistenciaNoDejaMovimientosYSinCodigoQuedaNulo() {
        Producto p = caja.productosJefe.crear(galletas("   "), 0);
        assertNull(p.codigoBarras());
        assertTrue(caja.inventario.historial(p.id(), 10, null).isEmpty());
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
    void elCambioDePrecioYDeCostoQuedanEnLaBitacoraYLosDemasCambiosNo() {
        Producto leche = caja.leche;
        long antes = entero("SELECT COUNT(*) FROM bitacora WHERE evento IN ('CAMBIO_PRECIO', 'CAMBIO_COSTO')");
        editar(leche, new DatosProducto(leche.codigoBarras(), "Leche entera 1 litro", null, null,
                Unidad.PIEZA, leche.precioCentavos(), leche.costoCentavos(), 10 * PIEZA, false));
        assertEquals(antes, entero("SELECT COUNT(*) FROM bitacora WHERE evento IN ('CAMBIO_PRECIO', 'CAMBIO_COSTO')"));

        Producto editada = editar(leche, new DatosProducto(leche.codigoBarras(), "Leche entera 1 litro", null, null,
                Unidad.PIEZA, 3100, leche.costoCentavos(), 10 * PIEZA, false));
        assertEquals(3100, editada.precioCentavos());
        assertEquals(leche.existencia(), editada.existencia(), "Editar no toca la existencia");
        var registro = caja.datos.bitacora.ultimos(1).get(0);
        assertEquals(Evento.CAMBIO_PRECIO, registro.evento());
        assertEquals("Leche entera 1 litro: $29.50 → $31.00", registro.detalle());

        editar(leche, new DatosProducto(leche.codigoBarras(), "Leche entera 1 litro", null, null,
                Unidad.PIEZA, 3100, 2000, 10 * PIEZA, false));
        assertEquals("CAMBIO_COSTO", ultimoEvento());
    }

    @Test
    void siOtraVentanaCambioElProductoNoSePisaSuCambio() {
        Producto cerveza = caja.cerveza;
        DatosProducto abierto = DatosProducto.de(vigente(cerveza));
        // Otra ventana le quita la marca de alcohol… y este formulario, abierto antes, cambia el nombre
        caja.productosJefe.editar(cerveza.id(), abierto, new DatosProducto(cerveza.codigoBarras(), cerveza.nombre(),
                null, null, Unidad.PIEZA, cerveza.precioCentavos(), cerveza.costoCentavos(), 0, false));
        ProductoDesactualizadoException e = assertThrows(ProductoDesactualizadoException.class,
                () -> caja.productosJefe.editar(cerveza.id(), abierto, new DatosProducto(cerveza.codigoBarras(),
                        "Cerveza clara lata", null, null, Unidad.PIEZA, cerveza.precioCentavos(),
                        cerveza.costoCentavos(), 0, true)));
        assertTrue(e.getMessage().contains("ya no es bebida alcohólica"), e.getMessage());
        assertFalse(e.vigente().esAlcohol(), "Trae la versión que comparó, para poner el formulario al día");
        assertEquals(cerveza.nombre(), vigente(cerveza).nombre(), "No se guardó");
        assertFalse(vigente(cerveza).esAlcohol(), "Se conservó el cambio de la otra ventana");
    }

    @Test
    void laUnidadNoCambiaDespuesDelPrimerMovimiento() {
        DatosProducto aKilo = new DatosProducto(caja.leche.codigoBarras(), caja.leche.nombre(), null, null, Unidad.KG,
                caja.leche.precioCentavos(), 0, 0, false);
        assertTrue(caja.productosJefe.unidadFija(caja.leche.id()));
        assertThrows(ValidacionException.class, () -> editar(caja.leche, aKilo));

        Producto nuevo = caja.productosJefe.crear(galletas(null), 0);
        assertFalse(caja.productosJefe.unidadFija(nuevo.id()));
        Producto granel = editar(nuevo, new DatosProducto(null, "Avena a granel", null, null, Unidad.KG, 4500, 0, 0, false));
        assertEquals(Unidad.KG, granel.unidad());
    }

    @Test
    void laUnidadTampocoCambiaSiElProductoEstaEnUnaVentaEnPausa() {
        Producto nuevo = caja.productosJefe.crear(new DatosProducto("9901", "Chicle", null, null, Unidad.PIEZA,
                200, 0, 0, false), 0);
        Sesion.iniciar(caja.ana, null);
        caja.abrirCaja(50_000);
        Ticket ticket = new Ticket();
        caja.ventas.agregar(ticket, nuevo, 2 * PIEZA);
        caja.ventas.pausar(ticket, "");
        Sesion.iniciar(caja.jefe, null);
        assertTrue(caja.productosJefe.unidadFija(nuevo.id()));
        assertThrows(ValidacionException.class, () -> editar(nuevo, new DatosProducto("9901", "Chicle", null, null,
                Unidad.KG, 200, 0, 0, false)));
    }

    @Test
    void cajaNoCobraNiAgregaUnRenglonCuyaUnidadCambio() {
        // Sin movimientos ni ventas en pausa, el jefe sí puede cambiarle la unidad… pero Caja lo detecta
        Producto nuevo = caja.productosJefe.crear(new DatosProducto("9902", "Cacahuate", null, null, Unidad.PIEZA,
                1000, 0, 0, false), 0);
        Sesion.iniciar(caja.ana, null);
        caja.abrirCaja(50_000);
        Ticket ticket = new Ticket();
        caja.ventas.agregar(ticket, nuevo, 2 * PIEZA);
        Sesion.iniciar(caja.jefe, null);
        editar(nuevo, new DatosProducto("9902", "Cacahuate a granel", null, null, Unidad.KG, 12000, 0, 0, false));
        Sesion.iniciar(caja.ana, null);
        ValidacionException cobro = assertThrows(ValidacionException.class, () -> caja.ventas.cobrar(ticket,
                List.of(new Pago(MetodoPago.EFECTIVO, ticket.totalCentavos(), ""))));
        assertTrue(cobro.getMessage().contains("kilo"), cobro.getMessage());
        // Agregar con la unidad vieja (el producto en pantalla) tampoco pasa
        assertThrows(ValidacionException.class, () -> caja.ventas.agregar(new Ticket(), nuevo, PIEZA));
        assertEquals(0, vigente(nuevo).existencia(), "No se descontó nada");
    }

    @Test
    void unCajeroNoPuedeAdministrarElCatalogoNiElInventario() {
        Sesion.iniciar(caja.ana, null);
        assertThrows(ValidacionException.class, () -> caja.productosJefe.listar(FiltroProductos.TODOS));
        assertThrows(ValidacionException.class, () -> caja.productosJefe.crear(galletas(null), 0));
        assertThrows(ValidacionException.class, () -> caja.categorias.crear("Botanas"));
        assertThrows(ValidacionException.class, () -> caja.categorias.listar(true));
        assertThrows(ValidacionException.class, () -> caja.inventario.historial(null, 10, null));
        assertThrows(ValidacionException.class, () -> caja.inventario.stockBajo());
        assertThrows(ValidacionException.class,
                () -> caja.inventario.entrada(caja.leche.id(), Unidad.PIEZA, PIEZA, null, null, ""));
        assertThrows(ValidacionException.class,
                () -> caja.inventario.ajustar(caja.leche.id(), Unidad.PIEZA, MotivoAjuste.MERMA, PIEZA, null, ""));
    }

    @Test
    void desactivarQuitaElProductoDeCajaYConservaSuHistorial() {
        caja.productosJefe.cambiarActivo(caja.leche.id(), false);
        assertEquals("PRODUCTO_DESACTIVADO", ultimoEvento());
        assertThrows(ValidacionException.class, () -> caja.catalogo.porCodigo(caja.leche.codigoBarras()));
        assertFalse(caja.inventario.historial(caja.leche.id(), 10, null).isEmpty());
        assertFalse(caja.productosJefe.listar(FiltroProductos.TODOS).stream().anyMatch(p -> p.id() == caja.leche.id()));
        assertTrue(caja.productosJefe.listar(new FiltroProductos("leche", null, true, false)).stream()
                .anyMatch(p -> p.id() == caja.leche.id()), "Con «incluir desactivados» sí aparece");
        caja.productosJefe.cambiarActivo(caja.leche.id(), true);
        assertEquals(caja.leche.id(), caja.catalogo.porCodigo(caja.leche.codigoBarras()).producto().id());
    }

    @Test
    void laBusquedaIgnoraMayusculasYAcentosYEsLiteral() {
        Categoria lacteos = caja.categorias.crear("Lácteos");
        caja.productosJefe.crear(new DatosProducto(null, "Yogur 100% natural", lacteos.id(), null, Unidad.PIEZA,
                1500, 0, 0, false), 0);
        caja.productosJefe.crear(new DatosProducto(null, "Café ÁGUILA molido", null, null, Unidad.PIEZA,
                6500, 0, 0, false), 0);
        assertEquals(1, caja.productosJefe.listar(new FiltroProductos("100%", null, false, false)).size());
        assertEquals(1, caja.productosJefe.listar(new FiltroProductos("", lacteos.id(), false, false)).size());
        assertEquals(0, caja.productosJefe.listar(new FiltroProductos("_", null, false, false)).size(),
                "El guion bajo se busca literal");
        assertEquals(1, caja.productosJefe.listar(new FiltroProductos("cafe aguila", null, false, false)).size());
        Sesion.iniciar(caja.ana, null);
        assertEquals(1, caja.catalogo.buscar("CAFÉ").size(), "También en la búsqueda de Caja (F2)");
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
        Producto editado = editar(yogur, new DatosProducto(null, "Yogur natural", lacteos.id(), null, Unidad.PIEZA,
                1600, 0, 0, false));
        assertEquals(lacteos.id(), editado.categoriaId(), "Conserva su categoría desactivada");
        ValidacionException duplicada = assertThrows(ValidacionException.class, () -> caja.categorias.crear("Lácteos"));
        assertTrue(duplicada.getMessage().contains("reactívala"), duplicada.getMessage());
    }

    // ---------- Inventario ----------

    @Test
    void laEntradaSumaActualizaElCostoYGuardaElProveedor() {
        long golfo = proveedor("Lácteos del Golfo", true);
        CambioExistencia cambio = caja.inventario.entrada(caja.leche.id(), Unidad.PIEZA, 12 * PIEZA, 1500L, golfo,
                " factura 123 ");
        assertEquals(20 * PIEZA, cambio.antes());
        assertEquals(32 * PIEZA, cambio.despues());
        Producto leche = vigente(caja.leche);
        assertEquals(32 * PIEZA, leche.existencia());
        assertEquals(1500, leche.costoCentavos(), "Último costo");
        assertEquals("CAMBIO_COSTO", ultimoEvento(), "El cambio de costo queda en la bitácora");
        Movimiento m = caja.inventario.historial(caja.leche.id(), 1, null).get(0);
        assertEquals("Entrada de Lácteos del Golfo: factura 123", m.referencia());
        assertEquals("Lácteos del Golfo", m.proveedor());
        assertEquals(1500L, m.costoUnitario());

        // Sin costo, o con costo 0 (= no se sabe): la existencia sube y el costo del producto no cambia
        caja.inventario.entrada(caja.leche.id(), Unidad.PIEZA, PIEZA, null, null, "");
        caja.inventario.entrada(caja.leche.id(), Unidad.PIEZA, PIEZA, 0L, null, "");
        assertEquals(1500, vigente(caja.leche).costoCentavos());
        assertNull(caja.inventario.historial(caja.leche.id(), 1, null).get(0).costoUnitario());
    }

    @Test
    void laEntradaRechazaDesactivadosProveedoresInactivosYCantidadesInvalidas() {
        long inactivo = proveedor("Viejo proveedor", false);
        long id = caja.leche.id();
        assertThrows(ValidacionException.class, () -> caja.inventario.entrada(id, Unidad.PIEZA, PIEZA, null, inactivo, ""));
        assertThrows(ValidacionException.class, () -> caja.inventario.entrada(id, Unidad.PIEZA, 0, null, null, ""));
        assertThrows(ValidacionException.class, () -> caja.inventario.entrada(id, Unidad.PIEZA, 500, null, null, ""));
        assertThrows(ValidacionException.class, () -> caja.inventario.entrada(id, Unidad.PIEZA, PIEZA, -1L, null, ""));
        assertThrows(InventarioDesactualizadoException.class,
                () -> caja.inventario.entrada(id, Unidad.KG, 2000, null, null, ""), "Capturada en otra unidad");
        caja.productosJefe.cambiarActivo(id, false);
        assertThrows(ValidacionException.class, () -> caja.inventario.entrada(id, Unidad.PIEZA, PIEZA, null, null, ""));
        assertEquals(20 * PIEZA, caja.existencia(caja.leche), "Nada cambió");
    }

    @Test
    void mermaYConteoAjustanLaExistenciaYQuedanEnLaBitacora() {
        CambioExistencia merma = ajustar(caja.leche, MotivoAjuste.MERMA, 2 * PIEZA, "caducadas");
        assertEquals(18 * PIEZA, merma.despues());
        var registro = caja.datos.bitacora.ultimos(1).get(0);
        assertEquals(Evento.AJUSTE_INVENTARIO, registro.evento());
        assertEquals("Leche entera 1 L: -2 (Merma: caducadas); existencia 20 → 18", registro.detalle());

        assertThrows(ValidacionException.class, () -> ajustar(caja.leche, MotivoAjuste.CONTEO, 18 * PIEZA, ""), "Ya es 18");
        CambioExistencia conteo = ajustar(caja.leche, MotivoAjuste.CONTEO, 25 * PIEZA, "");
        assertEquals(25 * PIEZA, conteo.despues());
        Movimiento m = caja.inventario.historial(caja.leche.id(), 1, null).get(0);
        assertEquals(TipoMovimiento.AJUSTE, m.tipo());
        assertEquals(7 * PIEZA, m.cantidad());

        // Granel: kilos con gramos; el conteo puede dejarlo en cero
        ajustar(caja.queso, MotivoAjuste.CONTEO, 1250, "");
        assertEquals(1250, caja.existencia(caja.queso));
        ajustar(caja.queso, MotivoAjuste.CONTEO, 0, "se terminó");
        assertEquals(0, caja.existencia(caja.queso));

        assertThrows(ValidacionException.class, () -> ajustar(caja.leche, MotivoAjuste.MERMA, 0, ""));
        assertThrows(ValidacionException.class, () -> ajustar(caja.leche, MotivoAjuste.CONTEO, 2500, ""), "Piezas completas");
        assertThrows(ValidacionException.class, () -> ajustar(caja.leche, null, PIEZA, ""));
    }

    @Test
    void unaMermaMayorQueLaExistenciaLaDejaEnNegativo() {
        CambioExistencia c = ajustar(caja.leche, MotivoAjuste.MERMA, 25 * PIEZA, "inundación");
        assertEquals(-5 * PIEZA, c.despues(), "Se registra lo que se perdió (la pantalla lo confirma antes)");
        assertTrue(caja.inventario.stockBajo().stream().anyMatch(p -> p.id() == caja.leche.id()),
                "Y aparece como pendiente de resurtir");
    }

    @Test
    void unConteoSobreUnaExistenciaQueCambioNoSeGuardaHastaRevisarlo() {
        var vista = caja.inventario.referencia(caja.leche.id()); // 20 en el anaquel según la pantalla
        vender(caja.leche, 2); // mientras el jefe contaba
        InventarioDesactualizadoException e = assertThrows(InventarioDesactualizadoException.class,
                () -> caja.inventario.ajustar(caja.leche.id(), Unidad.PIEZA, MotivoAjuste.CONTEO, 20 * PIEZA, vista, ""));
        assertTrue(e.getMessage().contains("de 20 a 18"), e.getMessage());
        assertEquals(18 * PIEZA, e.referencia().existencia(), "Trae la referencia que comparó");
        assertEquals(18 * PIEZA, caja.existencia(caja.leche), "No se guardó");
        // Otra venta llega DESPUÉS del aviso: reintentar con la referencia del aviso la detecta también
        vender(caja.leche, 1);
        assertThrows(InventarioDesactualizadoException.class, () -> caja.inventario.ajustar(caja.leche.id(),
                Unidad.PIEZA, MotivoAjuste.CONTEO, 20 * PIEZA, e.referencia(), ""));
        // Revisado: el jefe confirma con la referencia al día
        caja.inventario.ajustar(caja.leche.id(), Unidad.PIEZA, MotivoAjuste.CONTEO, 16 * PIEZA,
                caja.inventario.referencia(caja.leche.id()), "");
        assertEquals(16 * PIEZA, caja.existencia(caja.leche));
    }

    @Test
    void unConteoDetectaMovimientosAunqueElSaldoQuedeIgual() {
        var vista = caja.inventario.referencia(caja.leche.id()); // 20
        vender(caja.leche, 2);                                                   // 18
        caja.inventario.entrada(caja.leche.id(), Unidad.PIEZA, 2 * PIEZA, null, null, ""); // otra vez 20
        InventarioDesactualizadoException e = assertThrows(InventarioDesactualizadoException.class,
                () -> caja.inventario.ajustar(caja.leche.id(), Unidad.PIEZA, MotivoAjuste.CONTEO, 18 * PIEZA, vista, ""));
        assertTrue(e.getMessage().contains("sigue en 20"), e.getMessage());
        assertEquals(20 * PIEZA, caja.existencia(caja.leche), "No se descontó nada");
    }

    @Test
    void unaMermaNegativaSeRevisaSiLaExistenciaCambioDesdeQueSeConfirmo() {
        var vista = caja.inventario.referencia(caja.leche.id()); // 20: una merma de 2 dejaría 18
        vender(caja.leche, 19);                                  // queda 1
        assertThrows(InventarioDesactualizadoException.class,
                () -> caja.inventario.ajustar(caja.leche.id(), Unidad.PIEZA, MotivoAjuste.MERMA, 2 * PIEZA, vista, ""));
        assertEquals(PIEZA, caja.existencia(caja.leche), "No se guardó");
        // Si no queda en negativo, el cambio de existencia no importa: la merma es lo que se perdió
        CambioExistencia c = caja.inventario.ajustar(caja.leche.id(), Unidad.PIEZA, MotivoAjuste.MERMA, PIEZA, vista, "");
        assertEquals(0, c.despues());
        assertEquals(Unidad.PIEZA, c.unidad());
    }

    @Test
    void lasExistenciasNegativasSiempreSonAlerta() {
        // Sin mínimo y en negativo (se vendió sin existencia registrada): aparece primero
        ajustar(caja.cerveza, MotivoAjuste.CONTEO, 0, "");
        ajustar(caja.cerveza, MotivoAjuste.MERMA, PIEZA, "");
        editar(caja.leche, new DatosProducto(caja.leche.codigoBarras(), caja.leche.nombre(), null, null, Unidad.PIEZA,
                caja.leche.precioCentavos(), 0, 25 * PIEZA, false));
        List<Producto> bajo = caja.inventario.stockBajo();
        assertEquals("Cerveza lata 355 ml", bajo.get(0).nombre(), "Lo negativo primero");
        assertTrue(bajo.get(0).requiereResurtir());
        assertEquals(2, caja.productosJefe.listar(new FiltroProductos("", null, false, true)).size());
    }

    @Test
    void loAgotadoSeResurteAunqueNoTengaMinimo() {
        // Cerveza sin mínimo y en 0: se resurte, después de lo negativo y antes de lo que está en su mínimo
        ajustar(caja.cerveza, MotivoAjuste.CONTEO, 0, "");
        editar(caja.leche, new DatosProducto(caja.leche.codigoBarras(), caja.leche.nombre(), null, null, Unidad.PIEZA,
                caja.leche.precioCentavos(), 0, 25 * PIEZA, false));
        List<Producto> bajo = caja.inventario.stockBajo();
        assertEquals(List.of("Cerveza lata 355 ml", "Leche entera 1 L"), bajo.stream().map(Producto::nombre).toList());
        assertEquals("Agotado", bajo.get(0).marcaResurtir());
        assertEquals("Bajo", bajo.get(1).marcaResurtir());
        assertEquals(2, caja.productosJefe.listar(new FiltroProductos("", null, false, true)).size());
    }

    @Test
    void elStockBajoMuestraPrimeroLoMasUrgente() {
        // leche 20 (mín 25: 80 %), queso 5 kg (mín 10: 50 %)
        editar(caja.leche, new DatosProducto(caja.leche.codigoBarras(), caja.leche.nombre(), null, null, Unidad.PIEZA,
                caja.leche.precioCentavos(), 0, 25 * PIEZA, false));
        editar(caja.queso, new DatosProducto(null, caja.queso.nombre(), null, null, Unidad.KG,
                caja.queso.precioCentavos(), 0, 10 * PIEZA, false));
        List<Producto> bajo = caja.inventario.stockBajo();
        assertEquals(List.of("Queso fresco", "Leche entera 1 L"), bajo.stream().map(Producto::nombre).toList());
        assertEquals(2, caja.productosJefe.listar(new FiltroProductos("", null, false, true)).size());
    }

    @Test
    void elHistorialVaDelMasRecienteAlMasAntiguoYSeCargaPorPaginas() {
        caja.inventario.entrada(caja.leche.id(), Unidad.PIEZA, PIEZA, null, null, "primera");
        caja.reloj.avanzar(java.time.Duration.ofMinutes(5));
        caja.inventario.entrada(caja.leche.id(), Unidad.PIEZA, PIEZA, null, null, "segunda");
        caja.inventario.entrada(caja.leche.id(), Unidad.PIEZA, PIEZA, null, null, "tercera"); // misma hora
        List<Movimiento> pagina1 = caja.inventario.historial(caja.leche.id(), 2, null);
        assertEquals(List.of("Entrada: tercera", "Entrada: segunda"), pagina1.stream().map(Movimiento::referencia).toList());
        assertEquals("Don Beto", pagina1.get(0).usuario());
        List<Movimiento> pagina2 = caja.inventario.historial(caja.leche.id(), 2, pagina1.get(1));
        assertEquals(List.of("Entrada: primera", "Inventario inicial"),
                pagina2.stream().map(Movimiento::referencia).toList(), "Sigue donde terminó, sin repetir");
        assertTrue(caja.inventario.historial(caja.leche.id(), 2, pagina2.get(1)).isEmpty());
        assertTrue(caja.inventario.historial(null, 100, null).size() >= 6, "Todos los productos");
    }
}
