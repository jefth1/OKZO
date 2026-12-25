package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.CajaPrueba;
import com.pos.core.dao.VentaDAOSQLite;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Permiso;
import com.pos.core.session.Sesion;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Artículo común, precio de mayoreo y nota del ticket (1.2.2). */
class ComunYMayoreoTest {

    @TempDir
    Path carpeta;

    private CajaPrueba caja;
    private final Ticket ticket = new Ticket();

    @BeforeEach
    void preparar() {
        caja = new CajaPrueba(carpeta);
        Sesion.iniciar(caja.ana, null);
        caja.datos.permisosConcedidos.guardar(caja.ana.id(), Permiso.porOmision());
        caja.turnos.abrir(50_000);
    }

    @AfterEach
    void cerrarSesion() {
        Sesion.cerrar();
    }

    private static List<Pago> exacto(Ticket t) {
        return List.of(new Pago(MetodoPago.EFECTIVO, t.totalCentavos(), ""));
    }

    @Test
    void unArticuloComunSeCobraSinTocarElCatalogoNiLaExistencia() {
        int antes = caja.productos.listar(FiltroProductos.TODOS).size();
        caja.ventas.agregarComun(ticket, "  Dulces   sueltos ", 3000, 150);
        caja.ventas.agregarComun(ticket, "", 1000, 1000);
        assertEquals("Dulces sueltos", ticket.renglones().get(0).nombre());
        assertEquals("Artículo común", ticket.renglones().get(1).nombre());
        assertEquals(1_450, ticket.totalCentavos());
        assertTrue(caja.ventas.revisarCatalogo(ticket).preciosCambiados().isEmpty(), "Su precio es el que se escribió");
        // Se puede dejar pendiente y retomar
        long id = caja.ventas.pausar(ticket, "Ticket 1");
        assertTrue(caja.ventas.reanudar(ticket, id).noDisponibles().isEmpty());
        long folio = caja.ventas.cobrar(ticket, exacto(ticket)).folio();
        assertEquals(antes, caja.productos.listar(FiltroProductos.TODOS).size(), "No aparece en el catálogo");
        assertTrue(caja.productos.buscarPorTexto("comun", 10).isEmpty());
        assertTrue(caja.productos.stockBajo().stream().noneMatch(p -> p.nombre().equals("Artículo común")));
        long comun = caja.productos.articuloComun();
        assertFalse(caja.productos.tieneMovimientos(comun));
        // Devolverlo tampoco le pone existencia
        var venta = caja.devoluciones.buscar(folio);
        caja.devoluciones.devolver(folio, java.util.Map.of(venta.lineas().get(0).lineaId(), 1000L),
                caja.autorizar(AuthService.Autorizacion.Operacion.DEVOLUCION));
        assertEquals(0, caja.productos.buscarPorId(comun).orElseThrow().existencia());
        assertEquals(comun, caja.productos.articuloComun(), "Es siempre el mismo");
    }

    @Test
    void unArticuloComunPideUnPrecioYElPermiso() {
        assertThrows(ValidacionException.class, () -> caja.ventas.agregarComun(ticket, "Algo", 1000, 0));
        assertThrows(ValidacionException.class, () -> caja.ventas.agregarComun(ticket, "Algo", 500, 100));
        permisos(Set.of(Permiso.VER_INVENTARIO));
        assertThrows(ValidacionException.class, () -> caja.ventas.agregarComun(ticket, "Algo", 1000, 100));
        assertTrue(ticket.vacio());
    }

    @Test
    void elMayoreoSeAplicaYSeQuitaEnElRenglonElegido() {
        var p = caja.leche;
        assertThrows(ValidacionException.class, () -> {
            caja.ventas.agregar(ticket, p, 2000);
            caja.ventas.alternarMayoreo(ticket, 0);
        }, "Sin precio de mayoreo se dice");
        mayoreo(p.id(), 2700L);
        assertTrue(caja.ventas.alternarMayoreo(ticket, 0));
        assertEquals(5_400, ticket.totalCentavos());
        // Lo que se escanea después va al mismo renglón, con el mismo precio
        caja.ventas.agregar(ticket, p, 1000);
        assertEquals(1, ticket.renglones().size());
        assertEquals(8_100, ticket.totalCentavos());
        assertTrue(caja.ventas.revisarCatalogo(ticket).preciosCambiados().isEmpty(), "No es un precio viejo");
        assertFalse(caja.ventas.alternarMayoreo(ticket, 0));
        assertEquals(8_850, ticket.totalCentavos());
        permisos(Set.of());
        assertThrows(ValidacionException.class, () -> caja.ventas.alternarMayoreo(ticket, 0));
    }

    @Test
    void elPrecioDeMayoreoVaPorDebajoDelNormal() {
        var p = caja.leche;
        Sesion.iniciar(caja.jefe, null);
        assertThrows(ValidacionException.class, () -> caja.productosJefe.cambiarPrecioMayoreo(p.id(), 2950L));
        assertThrows(ValidacionException.class, () -> caja.productosJefe.cambiarPrecioMayoreo(p.id(), 0L));
        caja.productosJefe.cambiarPrecioMayoreo(p.id(), 2800L);
        assertEquals(2800L, caja.productosJefe.precioMayoreo(p.id()));
        caja.productosJefe.cambiarPrecioMayoreo(p.id(), null);
        assertEquals(null, caja.productosJefe.precioMayoreo(p.id()));
        Sesion.iniciar(caja.ana, null);
        assertThrows(ValidacionException.class, () -> caja.productosJefe.cambiarPrecioMayoreo(p.id(), 2800L));
    }

    @Test
    void codigoYExistenciaDeCadaRenglon() {
        var p = caja.leche;
        caja.ventas.agregar(ticket, p, 1000);
        caja.ventas.agregarComun(ticket, "Dulce", 1000, 100);
        var datos = caja.ventas.datosDe(ticket);
        assertEquals("7501000000011", datos.get(0).codigo());
        assertEquals(p.unidad().formato(caja.productos.buscarPorId(p.id()).orElseThrow().existencia()), datos.get(0).existencia());
        assertEquals(new VentaService.DatosRenglon("", ""), datos.get(1));
        permisos(Set.of());
        assertEquals("", caja.ventas.datosDe(ticket).get(0).existencia(), "Sin permiso no ve existencias");
    }

    @Test
    void laNotaQuedaEnLaVenta() {
        caja.ventas.agregarComun(ticket, "Dulce", 1000, 100);
        assertThrows(ValidacionException.class, () -> caja.ventas.cobrar(ticket, exacto(ticket), null, null, "x".repeat(121)));
        var v = caja.ventas.cobrar(ticket, exacto(ticket), null, null, " Llevar a   Hidalgo 12 ");
        assertEquals("Llevar a Hidalgo 12", new VentaDAOSQLite(caja.datos.bd).nota(v.id()));
    }

    private void mayoreo(long id, Long centavos) {
        Sesion.iniciar(caja.jefe, null);
        caja.productosJefe.cambiarPrecioMayoreo(id, centavos);
        Sesion.iniciar(caja.ana, null);
    }

    private void permisos(Set<Permiso> nuevos) {
        Sesion.iniciar(caja.jefe, null);
        caja.datos.permisosConcedidos.guardar(caja.ana.id(), nuevos);
        Sesion.iniciar(caja.ana, null);
    }
}
