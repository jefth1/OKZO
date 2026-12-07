package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.CajaPrueba;
import com.pos.core.model.Evento;
import com.pos.core.model.Inventario.AltaPendiente;
import com.pos.core.model.Inventario.DatosProducto;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Inventario.MotivoAjuste;
import com.pos.core.model.Inventario.Movimiento;
import com.pos.core.model.Permiso;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.session.Sesion;
import java.nio.file.Path;
import java.util.EnumSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * G3c: el cajero da de alta productos (quedan por aprobar) y edita los campos que el jefe le permite. El jefe los
 * revisa y los aprueba.
 */
class CajeroDaDeAltaProductosTest {

    private static final long PIEZA = Unidad.MIL;

    @TempDir
    Path carpeta;

    private CajaPrueba caja;

    @BeforeEach
    void preparar() {
        caja = new CajaPrueba(carpeta);
    }

    @AfterEach
    void cerrarSesion() {
        Sesion.cerrar();
    }

    private void anaCon(Permiso... permisos) {
        Sesion.cerrar();
        caja.datos.permisosConcedidos.guardar(caja.ana.id(),
                permisos.length == 0 ? EnumSet.noneOf(Permiso.class) : EnumSet.of(permisos[0], permisos));
        Sesion.iniciar(caja.ana, null);
    }

    private void comoJefe() {
        Sesion.cerrar();
        Sesion.iniciar(caja.jefe, null);
    }

    private static DatosProducto galletas(long precio, long costo, Unidad unidad, boolean alcohol) {
        return new DatosProducto("7610", "Galletas María", null, null, unidad, precio, costo, 0, alcohol);
    }

    private static DatosProducto cambiar(DatosProducto d, String nombre, long precio, boolean alcohol) {
        return new DatosProducto(d.codigoBarras(), nombre, d.categoriaId(), d.proveedorId(), d.unidad(), precio,
                d.costoCentavos(), d.stockMinimo(), alcohol);
    }

    /** Ana da de alta Galletas María (con 12 piezas que llegaron) y queda por aprobar. */
    private Producto altaDeAna() {
        anaCon(Permiso.VER_INVENTARIO, Permiso.ALTA_PRODUCTOS, Permiso.REGISTRAR_ENTRADAS);
        return caja.productosJefe.crear(galletas(1850, 0, Unidad.PIEZA, false), 12 * PIEZA);
    }

    @Test
    void sinPermisoDeAltaNoDaDeAltaNiEdita() {
        anaCon(Permiso.VER_INVENTARIO, Permiso.REGISTRAR_ENTRADAS);
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> caja.productosJefe.crear(galletas(1850, 0, Unidad.PIEZA, false), 0));
        assertEquals("No tienes permiso para dar de alta o editar productos. Pídeselo al jefe.", e.getMessage());
        DatosProducto leche = DatosProducto.de(Permisos.sinCosto(caja.leche));
        assertThrows(ValidacionException.class, () -> caja.productosJefe.editar(caja.leche.id(), leche,
                cambiar(leche, "Leche Lala 1 L", leche.precioCentavos(), false)));
        assertThrows(ValidacionException.class, () -> caja.productosJefe.proveedores());
    }

    @Test
    void elAltaDelCajeroQuedaPorAprobarYLoQueLlegoPendiente() {
        Producto p = altaDeAna();
        assertTrue(p.porAprobar());
        assertEquals(0, caja.existencia(p), "Lo que llegó queda pendiente, sin movimiento");
        assertTrue(caja.inventario.historial(p.id(), 10, null).isEmpty());
        var registro = caja.datos.bitacora.ultimos(1).get(0);
        assertEquals(Evento.ALTA_PRODUCTO, registro.evento());
        assertEquals(Integer.valueOf(caja.ana.id()), registro.usuarioId());
        assertEquals("Galletas María a $18.50 por pza, por aprobar; llegaron 12 pza", registro.detalle());
        // Mientras está por aprobar no recibe entradas ni ajustes
        ValidacionException e = assertThrows(ValidacionException.class, () -> caja.inventario.entrada(p.id(),
                Unidad.PIEZA, 6 * PIEZA, null, null, ""));
        assertEquals("«Galletas María» está por aprobar: su mercancía entra al inventario cuando el jefe lo aprueba "
                + "en Productos.", e.getMessage());
        comoJefe();
        assertThrows(ValidacionException.class, () -> caja.inventario.ajustar(p.id(), Unidad.PIEZA,
                MotivoAjuste.MERMA, PIEZA, null, "se rompió"));
        assertEquals(1, caja.productosJefe.porAprobar(), "Inicio le dice al jefe cuántos hay");
        AltaPendiente alta = caja.productosJefe.altaPendiente(p.id()).orElseThrow();
        assertEquals("Ana López", alta.propuestoPor());
        assertEquals(12 * PIEZA, alta.cantidad());
        assertEquals(Unidad.PIEZA, alta.unidad());
    }

    @Test
    void sinCostoAlAprobarLaEntradaVaSinCosto() {
        // Se registra el costo que el jefe confirmó (el formulario le muestra el del alta); si lo deja vacío, sin costo
        anaCon(Permiso.VER_INVENTARIO, Permiso.ALTA_PRODUCTOS, Permiso.REGISTRAR_ENTRADAS, Permiso.PRECIOS_Y_COSTOS);
        Producto p = caja.productosJefe.crear(galletas(1850, 1200, Unidad.PIEZA, false), 12 * PIEZA);
        comoJefe();
        DatosProducto vista = DatosProducto.de(caja.productosJefe.buscar(p.id()));
        DatosProducto revisado = new DatosProducto("7610", "Galletas María", null, null, Unidad.PIEZA, 1900, 0, 0,
                false); // el jefe borró el costo de $12.00 que capturó Ana
        caja.productosJefe.aprobar(p.id(), vista, revisado, 12 * PIEZA);
        assertNull(caja.inventario.historial(p.id(), 1, null).get(0).costoUnitario());
    }

    @Test
    void cajaNoVendeLoQueEstaPorAprobar() {
        Producto p = altaDeAna();
        ValidacionException e = assertThrows(ValidacionException.class, () -> caja.catalogo.porCodigo("7610"));
        assertEquals("«Galletas María» está pendiente de aprobación del jefe: todavía no se puede vender.",
                e.getMessage());
        assertTrue(caja.catalogo.buscar("Galletas").isEmpty(), "La búsqueda de Caja no lo ofrece");
        comoJefe();
        caja.abrirCaja(50_000);
        e = assertThrows(ValidacionException.class, () -> caja.ventas.agregar(new Ticket(), p, PIEZA));
        assertEquals("«Galletas María» está pendiente de aprobación del jefe: todavía no se puede vender.",
                e.getMessage());
    }

    @Test
    void elJefeApruebaConLoQueLlegoYCajaYaLoVende() {
        Producto p = altaDeAna();
        comoJefe();
        DatosProducto vista = DatosProducto.de(caja.productosJefe.buscar(p.id()));
        DatosProducto revisado = new DatosProducto("7610", "Galletas María 170 g", null, null, Unidad.PIEZA, 1900, 1200,
                4 * PIEZA, false);
        Producto aprobado = caja.productosJefe.aprobar(p.id(), vista, revisado, 12 * PIEZA);
        assertFalse(aprobado.porAprobar());
        assertEquals(12 * PIEZA, caja.existencia(aprobado), "Lo que llegó entra al aprobar");
        Movimiento entrada = caja.inventario.historial(p.id(), 1, null).get(0);
        assertEquals("Ana López", entrada.usuario(), "La recibió el cajero");
        assertEquals("Alta del producto (la registró Ana López)", entrada.referencia());
        assertEquals(1200L, entrada.costoUnitario());
        assertEquals(0, caja.productosJefe.porAprobar());
        assertTrue(caja.productosJefe.altaPendiente(p.id()).isEmpty());
        var registro = caja.datos.bitacora.ultimos(1).get(0);
        assertEquals(Evento.PRODUCTO_APROBADO, registro.evento());
        assertEquals("Galletas María 170 g a $19.00 por pza (lo dio de alta Ana López; entraron 12 pza)",
                registro.detalle());
        assertEquals("Galletas María 170 g", caja.catalogo.porCodigo("7610").nombre(), "Caja ya lo vende");
        // Ya no se puede volver a aprobar
        ValidacionException e = assertThrows(ValidacionException.class, () -> caja.productosJefe.aprobar(p.id(),
                DatosProducto.de(aprobado), revisado, 0));
        assertTrue(e.getMessage().contains("ya no está por aprobar"), e.getMessage());
    }

    @Test
    void siElJefeCambiaLaUnidadApruebaConLaCantidadQueRevisa() {
        anaCon(Permiso.VER_INVENTARIO, Permiso.ALTA_PRODUCTOS, Permiso.REGISTRAR_ENTRADAS);
        Producto p = caja.productosJefe.crear(new DatosProducto(null, "Frijol bayo", null, null, Unidad.PIEZA, 3200, 0,
                0, false), 5 * PIEZA);
        comoJefe();
        DatosProducto vista = DatosProducto.de(caja.productosJefe.buscar(p.id()));
        DatosProducto aGranel = new DatosProducto(null, "Frijol bayo", null, null, Unidad.KG, 3200, 0, 0, false);
        Producto aprobado = caja.productosJefe.aprobar(p.id(), vista, aGranel, 4_500);
        assertEquals(Unidad.KG, aprobado.unidad());
        assertEquals(4_500, caja.existencia(aprobado), "La cantidad que confirmó el jefe, en kilos");
    }

    @Test
    void siOtraVentanaCambioElProductoNoSeAprueba() {
        Producto p = altaDeAna();
        DatosProducto deAna = DatosProducto.de(p);
        comoJefe();
        DatosProducto vista = DatosProducto.de(caja.productosJefe.buscar(p.id()));
        anaCon(Permiso.VER_INVENTARIO, Permiso.ALTA_PRODUCTOS);
        caja.productosJefe.editar(p.id(), deAna, cambiar(deAna, "Galletas Marías", 2000, false));
        comoJefe();
        assertThrows(ProductoService.ProductoDesactualizadoException.class,
                () -> caja.productosJefe.aprobar(p.id(), vista, vista, 12 * PIEZA));
        assertEquals(0, caja.existencia(p), "No entró nada");
        assertEquals(1, caja.productosJefe.porAprobar());
    }

    @Test
    void elCajeroSinCostosNoPoneCostoYNoRecibeMercanciaSinEntradas() {
        anaCon(Permiso.VER_INVENTARIO, Permiso.ALTA_PRODUCTOS);
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> caja.productosJefe.crear(galletas(1850, 1200, Unidad.PIEZA, false), 0));
        assertEquals("No tienes permiso para cambiar precios y costos. Pídeselo al jefe.", e.getMessage());
        e = assertThrows(ValidacionException.class,
                () -> caja.productosJefe.crear(galletas(1850, 0, Unidad.PIEZA, false), 12 * PIEZA));
        assertEquals("No tienes permiso para registrar entradas de mercancía. Pídeselo al jefe.", e.getMessage());
        Producto p = caja.productosJefe.crear(galletas(1850, 0, Unidad.PIEZA, true), 0);
        assertTrue(p.esAlcohol(), "Puede marcarlo como alcohol al darlo de alta");
    }

    @Test
    void conDatosCambiaNombreYMinimoPeroNoPrecioNiCostoYConservaElCostoQueNoVe() {
        anaCon(Permiso.VER_INVENTARIO, Permiso.ALTA_PRODUCTOS);
        Producto leche = caja.productosJefe.buscar(caja.leche.id());
        DatosProducto vista = DatosProducto.de(leche);
        assertEquals(0, vista.costoCentavos(), "No ve el costo");
        ValidacionException e = assertThrows(ValidacionException.class, () -> caja.productosJefe.editar(leche.id(),
                vista, cambiar(vista, vista.nombre(), vista.precioCentavos() + 100, false)));
        assertEquals("No tienes permiso para cambiar precios y costos. Pídeselo al jefe.", e.getMessage());
        Producto editado = caja.productosJefe.editar(leche.id(), vista, new DatosProducto(vista.codigoBarras(),
                "Leche Lala 1 L", vista.categoriaId(), vista.proveedorId(), vista.unidad(), vista.precioCentavos(), 0,
                6 * PIEZA, false));
        assertEquals("Leche Lala 1 L", editado.nombre());
        assertEquals(0, editado.costoCentavos(), "Sigue sin ver el costo");
        assertEquals(caja.leche.costoCentavos(), caja.productos.buscarPorId(leche.id()).orElseThrow().costoCentavos(),
                "Y el costo guardado no cambió");
        var registro = caja.datos.bitacora.ultimos(1).get(0);
        assertEquals(Evento.PRODUCTO_EDITADO, registro.evento());
        assertEquals(Integer.valueOf(caja.ana.id()), registro.usuarioId());
        assertTrue(registro.detalle().startsWith("Leche entera 1 L: nombre (ahora «Leche Lala 1 L»), stock mínimo"),
                registro.detalle());
    }

    @Test
    void conPreciosCambiaPrecioYCostoPeroNoNombre() {
        anaCon(Permiso.VER_INVENTARIO, Permiso.PRECIOS_Y_COSTOS);
        Producto leche = caja.productosJefe.buscar(caja.leche.id());
        DatosProducto vista = DatosProducto.de(leche);
        assertEquals(caja.leche.costoCentavos(), vista.costoCentavos(), "Con el permiso ve el costo");
        assertThrows(ValidacionException.class, () -> caja.productosJefe.editar(leche.id(), vista,
                cambiar(vista, "Leche Lala 1 L", vista.precioCentavos(), false)));
        Producto editado = caja.productosJefe.editar(leche.id(), vista,
                cambiar(vista, vista.nombre(), vista.precioCentavos() + 150, false));
        assertEquals(vista.precioCentavos() + 150, editado.precioCentavos());
        var registro = caja.datos.bitacora.ultimos(1).get(0);
        assertEquals(Evento.CAMBIO_PRECIO, registro.evento());
        assertEquals(Integer.valueOf(caja.ana.id()), registro.usuarioId());
    }

    @Test
    void elCajeroMarcaAlcoholPeroNoLoQuita() {
        anaCon(Permiso.VER_INVENTARIO, Permiso.ALTA_PRODUCTOS);
        DatosProducto leche = DatosProducto.de(caja.productosJefe.buscar(caja.leche.id()));
        Producto marcado = caja.productosJefe.editar(caja.leche.id(), leche,
                cambiar(leche, leche.nombre(), leche.precioCentavos(), true));
        assertTrue(marcado.esAlcohol());
        DatosProducto ahora = DatosProducto.de(marcado);
        ValidacionException e = assertThrows(ValidacionException.class, () -> caja.productosJefe.editar(
                caja.leche.id(), ahora, cambiar(ahora, ahora.nombre(), ahora.precioCentavos(), false)));
        assertEquals("Solo el jefe puede quitar la marca de bebida alcohólica.", e.getMessage());
        comoJefe();
        DatosProducto delJefe = DatosProducto.de(caja.productosJefe.buscar(caja.leche.id()));
        assertFalse(caja.productosJefe.editar(caja.leche.id(), delJefe,
                cambiar(delJefe, delJefe.nombre(), delJefe.precioCentavos(), false)).esAlcohol(), "El jefe sí");
    }

    @Test
    void enSuPropuestaElCajeroAjustaElPrecioSinPermisoDePrecios() {
        Producto p = altaDeAna();
        anaCon(Permiso.VER_INVENTARIO, Permiso.ALTA_PRODUCTOS);
        DatosProducto vista = DatosProducto.de(caja.productosJefe.buscar(p.id()));
        Producto corregido = caja.productosJefe.editar(p.id(), vista, cambiar(vista, vista.nombre(), 1950, false));
        assertEquals(1950, corregido.precioCentavos(), "Es una propuesta: el jefe la revisa al aprobar");
        assertTrue(corregido.porAprobar());
    }

    @Test
    void elJefeVeLosProductosPorAprobarEnLaListaYNoCuentaLosDesactivados() {
        Producto p = altaDeAna();
        comoJefe();
        assertTrue(caja.productosJefe.listar(new FiltroProductos("Galletas", null, false, false)).get(0).porAprobar());
        caja.productosJefe.cambiarActivo(p.id(), false);
        assertEquals(0, caja.productosJefe.porAprobar(), "Desactivarlo es rechazar la propuesta");
        DatosProducto vista = DatosProducto.de(caja.productosJefe.buscar(p.id()));
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> caja.productosJefe.aprobar(p.id(), vista, vista, 12 * PIEZA));
        assertEquals("«Galletas María» está desactivado: reactívalo antes de aprobarlo.", e.getMessage());
        assertEquals(0, caja.existencia(p), "No entró nada");
    }

    @Test
    void sinPermisoDeDatosNoMarcaAlcohol() {
        anaCon(Permiso.VER_INVENTARIO, Permiso.PRECIOS_Y_COSTOS);
        DatosProducto leche = DatosProducto.de(caja.productosJefe.buscar(caja.leche.id()));
        ValidacionException e = assertThrows(ValidacionException.class, () -> caja.productosJefe.editar(
                caja.leche.id(), leche, cambiar(leche, leche.nombre(), leche.precioCentavos(), true)));
        assertEquals("No tienes permiso para dar de alta o editar productos. Pídeselo al jefe.", e.getMessage());
    }

    @Test
    void laImportacionNoTocaLoQueEstaPorAprobar() throws Exception {
        altaDeAna();
        comoJefe();
        Path archivo = carpeta.resolve("entrada.xlsx");
        try (com.pos.core.util.LibroExcel libro = new com.pos.core.util.LibroExcel()) {
            libro.hoja("Inventario", ImportacionService.COLUMNAS.toArray(String[]::new));
            libro.fila(new Object[] {"7610", "Galletas María", null, null, null, null, null, "6", null});
            libro.guardar(archivo);
        }
        ImportacionService.Renglon r = caja.importacion.analizar(archivo).renglones().get(0);
        assertEquals(ImportacionService.Accion.ERROR, r.accion());
        assertEquals("«Galletas María» está por aprobar: apruébalo en Productos (con lo que llegó) o quítalo del "
                + "archivo.", r.detalle());
    }
}
