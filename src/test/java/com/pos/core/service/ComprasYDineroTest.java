package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.CajaPrueba;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Contacto;
import com.pos.core.model.DiasVisita;
import com.pos.core.model.Finanzas.Compra;
import com.pos.core.model.Finanzas.Concepto;
import com.pos.core.model.Finanzas.MovimientoDinero;
import com.pos.core.model.Finanzas.Pago;
import com.pos.core.model.Finanzas.ProductoDeProveedor;
import com.pos.core.model.Finanzas.RenglonCompra;
import com.pos.core.model.Finanzas.ResumenDinero;
import com.pos.core.model.Permiso;
import com.pos.core.model.Reportes.Periodo;
import com.pos.core.model.Unidad;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.session.Sesion;
import com.pos.core.util.LibroExcel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 1.1.0: días de visita, compras a proveedores, entradas y salidas de dinero y lo que se gana e invierte. */
class ComprasYDineroTest {

    private static final long PIEZA = Unidad.MIL;

    @TempDir
    Path carpeta;

    private CajaPrueba caja;
    private Contacto lala;

    @BeforeEach
    void preparar() {
        caja = new CajaPrueba(carpeta); // martes 1 de diciembre de 2026, 12:00
        comoJefe();
        lala = caja.proveedoresJefe.crear("Lala", "833 111 2222", "",
                DiasVisita.de(List.of(DayOfWeek.TUESDAY, DayOfWeek.FRIDAY)));
    }

    @AfterEach
    void cerrarSesion() {
        Sesion.cerrar();
    }

    private void comoJefe() {
        Sesion.iniciar(caja.jefe, null);
    }

    private void comoAna(Permiso... permisos) {
        caja.datos.permisosConcedidos.guardar(caja.ana.id(),
                permisos.length == 0 ? EnumSet.noneOf(Permiso.class) : EnumSet.of(permisos[0], permisos));
        Sesion.iniciar(caja.ana, null);
    }

    private static RenglonCompra piezas(long producto, long cuantas, Long costo, Long importe) {
        return new RenglonCompra(producto, Unidad.PIEZA, cuantas * PIEZA, costo, importe);
    }

    private ResumenDinero diciembre() {
        return caja.reportes.dinero(new Periodo(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), "diciembre"));
    }

    // ---------- Días de visita ----------

    @Test
    void losDiasDeVisitaSeGuardanYDicenCuandoVuelve() {
        assertEquals("Mar, Vie", DiasVisita.texto(lala.diasVisita()));
        LocalDate martes = LocalDate.of(2026, 12, 1);
        assertEquals(martes, DiasVisita.proxima(lala.diasVisita(), martes));
        assertEquals(martes.plusDays(3), DiasVisita.proxima(lala.diasVisita(), martes.plusDays(1)));
        assertNull(DiasVisita.proxima(DiasVisita.NINGUNO, martes));

        Contacto soloJueves = caja.proveedoresJefe.editar(lala.id(), lala, "Lala", "", "", DiasVisita.de(List.of(DayOfWeek.THURSDAY)));
        assertEquals("Jue", DiasVisita.texto(soloJueves.diasVisita()));
        // Alguien más lo editó mientras tanto: se avisa en lugar de pisar los días
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> caja.proveedoresJefe.editar(lala.id(), lala, "Lala", "", "", DiasVisita.TODOS));
        assertTrue(e.getMessage().contains("los días de visita"), e.getMessage());
    }

    // ---------- Caja: entradas y salidas ----------

    @Test
    void lasEntradasYSalidasCuentanEnElCorte() {
        comoAna(Permiso.MOVER_DINERO);
        caja.abrirCaja(50_000);
        caja.dinero.registrar(Concepto.CAMBIO, 20_000, "monedas", true);
        MovimientoDinero luz = caja.dinero.registrar(Concepto.GASTO, 15_000, " Luz ", true);
        caja.dinero.registrar(Concepto.RETIRO, 10_000, "", true);
        assertEquals("Luz", luz.detalle());

        var corte = caja.turnos.resumen();
        assertEquals(20_000, corte.entradasCentavos());
        assertEquals(25_000, corte.salidasCentavos());
        assertEquals(45_000, corte.esperadoCentavos());

        // No sale más de lo que hay, un gasto dice de qué es y el dinero fuera de la caja es cosa del jefe
        assertThrows(ValidacionException.class, () -> caja.dinero.registrar(Concepto.RETIRO, 45_001, "", true));
        assertThrows(ValidacionException.class, () -> caja.dinero.registrar(Concepto.GASTO, 100, "  ", true));
        assertThrows(ValidacionException.class, () -> caja.dinero.registrar(Concepto.GASTO, 100, "Renta", false));

        // Un movimiento después de abrir el corte obliga a revisarlo otra vez
        caja.dinero.anular(luz.id(), caja.autorizar(Operacion.ANULAR_DINERO));
        assertThrows(TurnoService.CorteDesactualizadoException.class, () -> caja.turnos.cerrar(corte, 45_000));
        assertEquals(60_000, caja.turnos.resumen().esperadoCentavos());
        assertThrows(ValidacionException.class, () -> caja.dinero.anular(luz.id(), caja.autorizar(Operacion.ANULAR_DINERO)));

        long retiro = caja.dinero.delTurno().stream().filter(m -> m.concepto() == Concepto.RETIRO).findFirst().orElseThrow().id();
        assertEquals(0, caja.cerrarCaja(60_000).diferenciaCentavos());
        assertThrows(ValidacionException.class, () -> caja.dinero.anular(retiro, caja.autorizar(Operacion.ANULAR_DINERO)),
                "Un corte hecho no cambia");
    }

    @Test
    void sinElPermisoUnCajeroNoMueveDinero() {
        comoAna(Permiso.VER_INVENTARIO, Permiso.REGISTRAR_ENTRADAS);
        caja.abrirCaja(50_000);
        assertThrows(ValidacionException.class, () -> caja.dinero.registrar(Concepto.CAMBIO, 100, "", true));
        assertThrows(ValidacionException.class, () -> caja.compras.registrar(lala.id(), List.of(), 100L, Pago.CAJA, ""));
        assertThrows(ValidacionException.class, () -> caja.compras.registrar(lala.id(),
                List.of(piezas(caja.leche.id(), 1, 100L, null)), null, Pago.CAJA, ""));
        assertEquals(20 * PIEZA, caja.existencia(caja.leche), "Todo o nada: tampoco entró la mercancía");
        assertThrows(ValidacionException.class, () -> caja.reportes.dinero(new Periodo(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1), "hoy")));
    }

    // ---------- Compras ----------

    @Test
    void unaCompraMeteLosProductosActualizaElCostoYSaleDeLaCaja() {
        caja.abrirCaja(100_000);
        // 12 leches a $21.00 y 2.5 kg de queso por $250.00 (a $100.00 el kilo)
        Compra c = caja.compras.registrar(lala.id(), List.of(piezas(caja.leche.id(), 12, 2_100L, null),
                new RenglonCompra(caja.queso.id(), Unidad.KG, 2_500, null, 25_000L)), null, Pago.CAJA, "nota 77");
        assertEquals(50_200, c.totalCentavos());
        assertEquals(2, c.productos());
        assertEquals(32 * PIEZA, caja.existencia(caja.leche));
        assertEquals(2_100, caja.productosJefe.buscar(caja.leche.id()).costoCentavos());
        assertEquals(10_000, caja.productosJefe.buscar(caja.queso.id()).costoCentavos());
        assertEquals(49_800, caja.turnos.resumen().esperadoCentavos());

        List<ProductoDeProveedor> suyos = caja.compras.productosDe(lala.id());
        assertEquals(List.of("Leche entera 1 L", "Queso fresco"), suyos.stream().map(p -> p.producto().nombre()).toList());
        assertEquals(25_200, suyos.get(0).gastadoCentavos());
        assertEquals(2_100, suyos.get(0).ultimoCostoCentavos());
        assertEquals(50_200, caja.compras.resumenes().get(lala.id()).mesCentavos());

        // No alcanza en la caja: no se registra nada
        assertThrows(ValidacionException.class, () -> caja.compras.registrar(lala.id(),
                List.of(piezas(caja.leche.id(), 100, 2_100L, null)), null, Pago.CAJA, ""));
        assertEquals(32 * PIEZA, caja.existencia(caja.leche));

        caja.compras.anular(c.id(), caja.autorizar(Operacion.ANULAR_DINERO));
        assertEquals(20 * PIEZA, caja.existencia(caja.leche));
        assertEquals(100_000, caja.turnos.resumen().esperadoCentavos());
        assertEquals(0, caja.compras.resumenes().containsKey(lala.id()) ? caja.compras.resumenes().get(lala.id()).totalCentavos() : 0);
        assertTrue(caja.compras.deProveedor(lala.id()).get(0).anulada());
    }

    @Test
    void loPagadoEnLaCajaSeDetallaDespuesSinContarDosVeces() {
        comoAna(Permiso.MOVER_DINERO, Permiso.VER_INVENTARIO, Permiso.REGISTRAR_ENTRADAS);
        caja.abrirCaja(50_000);
        Compra pago = caja.compras.registrar(lala.id(), List.of(), 30_000L, Pago.CAJA, "");
        assertTrue(pago.sinProductos());
        assertEquals(pago.id(), caja.compras.sinDetallar(lala.id()).orElseThrow().id());
        caja.compras.entradaDeCompra(pago.id(), caja.leche.id(), Unidad.PIEZA, 10 * PIEZA, 2_000L, "");
        // A medio detallar se sigue ofreciendo; completa, ya no
        assertTrue(caja.compras.sinDetallar(lala.id()).isPresent());
        caja.compras.agregarProductos(pago.id(), List.of(piezas(caja.cerveza.id(), 10, null, 10_000L)));
        assertFalse(caja.compras.sinDetallar(lala.id()).isPresent());

        comoJefe();
        assertEquals(30_000, diciembre().invertidoCentavos(), "El pago y sus productos son el mismo dinero");
        // Una entrada suelta con costo, desde Inventario, sí es otra compra
        caja.inventario.entrada(caja.leche.id(), Unidad.PIEZA, 5 * PIEZA, 2_000L, lala.id(), "");
        assertEquals(40_000, diciembre().invertidoCentavos());
        assertEquals(40_000, caja.compras.resumenes().get(lala.id()).totalCentavos());
        assertEquals(2, caja.compras.deProveedor(lala.id()).size());
    }

    @Test
    void loQueQuedaADeberSePagaDespues() {
        Compra deuda = caja.compras.registrar(lala.id(), List.of(piezas(caja.leche.id(), 10, 2_000L, null)), null,
                Pago.PENDIENTE, "");
        assertEquals(20_000, diciembre().porPagarCentavos());
        assertEquals(0, diciembre().movimientos().size(), "Aún no sale dinero");

        caja.abrirCaja(50_000);
        assertEquals(1, caja.compras.porPagar(lala.id()).size());
        caja.compras.pagar(deuda.id(), Pago.CAJA);
        assertEquals(30_000, caja.turnos.resumen().esperadoCentavos());
        assertEquals(0, diciembre().porPagarCentavos());
        assertEquals(20_000, diciembre().invertidoCentavos());
        assertThrows(ValidacionException.class, () -> caja.compras.pagar(deuda.id(), Pago.CAJA));

        // Anular ese pago la deja otra vez por pagar, con su mercancía
        caja.compras.anularPago(deuda.id(), caja.autorizar(Operacion.ANULAR_DINERO));
        assertEquals(50_000, caja.turnos.resumen().esperadoCentavos());
        assertEquals(20_000, diciembre().porPagarCentavos());
        assertEquals(30 * PIEZA, caja.existencia(caja.leche));
    }

    @Test
    void anularUnaCompraConSuCorteHechoNoCambiaElCorte() {
        caja.abrirCaja(50_000);
        Compra c = caja.compras.registrar(lala.id(), List.of(), 30_000L, Pago.CAJA, "");
        assertEquals(0, caja.cerrarCaja(20_000).diferenciaCentavos());
        assertThrows(ValidacionException.class, () -> caja.compras.anularPago(c.id(), caja.autorizar(Operacion.ANULAR_DINERO)));
        caja.compras.anular(c.id(), caja.autorizar(Operacion.ANULAR_DINERO));
        ResumenDinero r = diciembre();
        assertEquals(0, r.invertidoCentavos());
        assertFalse(r.movimientos().get(0).anulado(), "El dinero sí salió de esa caja");
    }

    @Test
    void soloElJefePagaUnaCompraConDineroQueNoEsDeLaCaja() {
        comoAna(Permiso.MOVER_DINERO, Permiso.VER_INVENTARIO, Permiso.REGISTRAR_ENTRADAS);
        caja.abrirCaja(50_000);
        List<RenglonCompra> leche = List.of(piezas(caja.leche.id(), 10, 2_000L, null));
        assertThrows(ValidacionException.class, () -> caja.compras.registrar(lala.id(), leche, null, Pago.FUERA, ""));
        assertEquals(20 * PIEZA, caja.existencia(caja.leche), "Todo o nada");
        Compra debe = caja.compras.registrar(lala.id(), leche, null, Pago.PENDIENTE, "");
        assertThrows(ValidacionException.class, () -> caja.compras.pagar(debe.id(), Pago.FUERA));
        comoJefe();
        assertEquals(Pago.FUERA, caja.compras.pagar(debe.id(), Pago.FUERA).pago());
    }

    @Test
    void elCajeroVeQueSeCompraPeroNoCuantoCuesta() {
        caja.compras.registrar(lala.id(), List.of(piezas(caja.leche.id(), 10, 2_000L, null)), null, Pago.FUERA, "");
        comoAna(Permiso.PROVEEDORES);
        ProductoDeProveedor p = caja.compras.productosDe(lala.id()).get(0);
        assertEquals(10 * PIEZA, p.cantidadComprada());
        assertEquals(0, p.ultimoCostoCentavos() + p.gastadoCentavos() + p.producto().costoCentavos());
        assertEquals(0, caja.compras.resumenes().get(lala.id()).totalCentavos());
        assertThrows(ValidacionException.class, () -> caja.compras.deProveedor(lala.id()));
    }

    // ---------- Lo que se gana y lo que se invierte ----------

    @Test
    void laGananciaNoRestaLaMercanciaDosVeces() throws Exception {
        caja.abrirCaja(100_000);
        caja.compras.registrar(lala.id(), List.of(piezas(caja.leche.id(), 20, 2_000L, null)), null, Pago.CAJA, "");
        Ticket ticket = new Ticket();
        caja.ventas.agregar(ticket, caja.leche, 2 * PIEZA); // $59.00; costaron $40.00
        caja.ventas.cobrar(ticket, List.of(new com.pos.core.model.Caja.Pago(MetodoPago.EFECTIVO, 5_900, null)));
        caja.dinero.registrar(Concepto.GASTO, 1_000, "Bolsas", true);
        caja.dinero.registrar(Concepto.GASTO, 500, "bolsas", true);
        caja.dinero.registrar(Concepto.OTRO_INGRESO, 300, "Cartón", true);
        caja.dinero.registrar(Concepto.RETIRO, 10_000, "", true);
        caja.dinero.registrar(Concepto.GASTO, 200, "Luz", false); // el jefe la pagó por transferencia

        ResumenDinero r = diciembre();
        assertEquals(5_900, r.ventasNetasCentavos());
        assertEquals(4_000, r.costoVendidoCentavos());
        assertEquals(1_700, r.gastosCentavos());
        assertEquals(5_900 - 4_000 - 1_700 + 300, r.gananciaCentavos());
        assertEquals(40_000, r.invertidoCentavos());
        assertEquals(10_000, r.retirosCentavos());
        assertEquals("bolsas", r.porGasto().get(0).nombre(), "«Bolsas» y «bolsas» son el mismo gasto");
        assertEquals(2, r.porGasto().get(0).veces());
        assertEquals("Lala", r.porProveedor().get(0).nombre());
        assertEquals(100_000 - 40_000 + 5_900 - 1_500 + 300 - 10_000, caja.turnos.resumen().esperadoCentavos());

        Path excel = carpeta.resolve("dinero.xlsx");
        assertEquals(6, caja.excel.exportarDinero(r, new LibroExcel.Destino(excel, true)).registros());
        assertTrue(Files.size(excel) > 0);
    }
}
