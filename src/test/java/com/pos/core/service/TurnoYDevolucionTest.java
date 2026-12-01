package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.CajaPrueba;
import com.pos.core.model.Caja.LineaVendida;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Caja.ResumenCorte;
import com.pos.core.model.Caja.Turno;
import com.pos.core.model.Caja.VentaDetalle;
import com.pos.core.model.Evento;
import com.pos.core.model.Unidad;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.session.Sesion;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TurnoYDevolucionTest {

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

    /** Vende y cobra; devuelve el folio. */
    private long vender(List<Pago> pagos, Object... productoYCantidad) {
        Ticket t = new Ticket();
        for (int i = 0; i < productoYCantidad.length; i += 2) {
            caja.ventas.agregar(t, (com.pos.core.model.Producto) productoYCantidad[i], (Long) productoYCantidad[i + 1]);
        }
        return caja.ventas.cobrar(t, pagos).folio();
    }

    // ---------- Turno ----------

    @Test
    void abrirLaCajaUnaSolaVez() {
        assertThrows(ValidacionException.class, () -> caja.turnos.abrir(-1));
        caja.abrirCaja(50_000);
        assertThrows(ValidacionException.class, () -> caja.turnos.abrir(10_000));
        assertEquals(Evento.TURNO_ABIERTO, caja.datos.bitacora.ultimos(1).get(0).evento());
    }

    @Test
    void elCorteCuadraEfectivoTarjetaYDevoluciones() {
        caja.abrirCaja(50_000);                                                          // fondo $500
        vender(List.of(new Pago(MetodoPago.EFECTIVO, 10_000, "")), caja.leche, 2 * PIEZA); // $59, cambio $41
        vender(List.of(new Pago(MetodoPago.TARJETA, 2_950, "1111")), caja.leche, PIEZA);   // $29.50 tarjeta
        long folio = vender(List.of(new Pago(MetodoPago.EFECTIVO, 6_300, "")), caja.queso, 350L); // $63 exacto
        caja.devoluciones.devolver(folio, Map.of(lineaDe(folio).lineaId(), 350L),
                caja.autorizar(Operacion.DEVOLUCION));                      // −$63 en efectivo

        ResumenCorte r = caja.turnos.resumen();
        assertEquals(3, r.numeroVentas());
        assertEquals(5_900 + 2_950 + 6_300, r.totalVendidoCentavos());
        assertEquals(5_900 + 6_300, r.efectivoNetoCentavos());
        assertEquals(2_950, r.tarjetaCentavos());
        assertEquals(6_300, r.devolucionesCentavos());
        assertEquals(50_000 + 5_900 + 6_300 - 6_300, r.esperadoCentavos());

        Turno cerrado = caja.turnos.cerrar(r.turnoId(), 55_400, r.esperadoCentavos());     // faltan $5.00
        assertEquals(-500, cerrado.diferenciaCentavos());
        assertTrue(caja.datos.bitacora.ultimos(1).get(0).detalle().contains("faltante de $5.00"));
        assertTrue(caja.turnos.abierto().isEmpty());
    }

    // ---------- Devoluciones ----------

    private LineaVendida lineaDe(long folio) {
        return caja.devoluciones.buscar(folio).lineas().get(0);
    }

    @Test
    void devolucionParcialRegresaExistenciaYReembolsa() {
        caja.abrirCaja(50_000);
        long folio = vender(List.of(new Pago(MetodoPago.EFECTIVO, 20_000, "")), caja.leche, 3 * PIEZA);
        long linea = lineaDe(folio).lineaId();

        long reembolso = caja.devoluciones.devolver(folio, Map.of(linea, PIEZA),
                caja.autorizar(Operacion.DEVOLUCION));
        assertEquals(2_950, reembolso);
        assertEquals(18 * PIEZA, caja.existencia(caja.leche));
        assertEquals(PIEZA, lineaDe(folio).cantidadDevuelta());
        assertEquals(Evento.DEVOLUCION, caja.datos.bitacora.ultimos(1).get(0).evento());

        // No se puede devolver más de lo que queda (2 piezas)
        assertThrows(ValidacionException.class, () -> caja.devoluciones.devolver(folio, Map.of(linea, 3 * PIEZA),
                caja.autorizar(Operacion.DEVOLUCION)));
    }

    @Test
    void devolverElRestoDeUnGranelReembolsaExactamenteLoCobrado() {
        caja.abrirCaja(50_000);
        // 0.333 kg × $45.99 = $15.31 (redondeado)
        var granel = caja.producto(null, "Frijol a granel", Unidad.KG, 4_599, 10, false);
        long folio = vender(List.of(new Pago(MetodoPago.EFECTIVO, 2_000, "")), granel, 333L);
        long linea = lineaDe(folio).lineaId();

        long primero = caja.devoluciones.devolver(folio, Map.of(linea, 111L),
                caja.autorizar(Operacion.DEVOLUCION));
        long resto = caja.devoluciones.devolver(folio, Map.of(linea, 222L),
                caja.autorizar(Operacion.DEVOLUCION));
        assertEquals(1_531, primero + resto, "Nunca más (ni menos) de lo cobrado");
    }

    @Test
    void devolucionValida() {
        caja.abrirCaja(50_000);
        long folio = vender(List.of(new Pago(MetodoPago.EFECTIVO, 3_000, "")), caja.leche, PIEZA);
        long linea = lineaDe(folio).lineaId();
        assertThrows(ValidacionException.class, () -> caja.devoluciones.buscar(999));
        assertThrows(ValidacionException.class, () -> caja.devoluciones.devolver(folio, Map.of(),
                caja.autorizar(Operacion.DEVOLUCION)));
        assertThrows(ValidacionException.class, () -> caja.devoluciones.devolver(folio, Map.of(linea, 500L),
                caja.autorizar(Operacion.DEVOLUCION)), "Piezas completas");
        assertThrows(ValidacionException.class, () -> caja.devoluciones.devolver(folio, Map.of(99_999L, PIEZA),
                caja.autorizar(Operacion.DEVOLUCION)), "Línea de otra venta");
        VentaDetalle sinCambios = caja.devoluciones.buscar(folio);
        assertEquals(0, sinCambios.lineas().get(0).cantidadDevuelta());
    }
}
