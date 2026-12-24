package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.CajaPrueba;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Contacto;
import com.pos.core.model.Fiado.Abono;
import com.pos.core.model.Finanzas.Concepto;
import com.pos.core.model.Reportes.Periodo;
import com.pos.core.model.Unidad;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.service.DevolucionService.Reembolso;
import com.pos.core.session.Sesion;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Fiado: vender a cuenta, abonos, límites, devoluciones y su efecto en el corte y la ganancia (1.2.0). */
class FiadoTest {

    @TempDir
    Path carpeta;
    private CajaPrueba caja;
    private final Ticket ticket = new Ticket();
    private long mary;

    @BeforeEach
    void preparar() {
        caja = new CajaPrueba(carpeta);
        caja.datos.permisosConcedidos.guardar(caja.ana.id(), com.pos.core.model.Permiso.porOmision());
        Sesion.iniciar(caja.jefe, null);
        mary = caja.fiado.guardarCliente(() -> caja.clientes.crear("Doña Mary", "", ""), true, 10_000L).id();
        Sesion.iniciar(caja.ana, null);
        caja.abrirCaja(50_000);
    }

    @AfterEach
    void cerrar() {
        Sesion.cerrar();
    }

    private static Pago pago(MetodoPago m, long c) {
        return new Pago(m, c, m == MetodoPago.FIADO ? "Doña Mary" : "");
    }

    /** Vende {@code leches} a $29.50 y fía {@code fiado}; lo demás en efectivo. @return folio */
    private long vender(int leches, long fiado) {
        caja.ventas.agregar(ticket, caja.leche, leches * Unidad.MIL);
        long total = ticket.totalCentavos();
        List<Pago> pagos = total == fiado ? List.of(pago(MetodoPago.FIADO, fiado))
                : List.of(pago(MetodoPago.FIADO, fiado), pago(MetodoPago.EFECTIVO, total - fiado));
        return caja.ventas.cobrar(ticket, pagos, mary, null).folio();
    }

    private long debe() {
        return caja.fiado.cuenta(mary).debeCentavos();
    }

    @Test
    void loFiadoCuentaComoVentaPeroNoComoEfectivoYElAbonoNoEsOtraVenta() {
        vender(2, 5_000); // 59.00: 50.00 fiados y 9.00 en efectivo
        assertEquals(5_000, debe());
        var r = caja.turnos.resumen();
        assertEquals(5_900, r.totalVendidoCentavos());
        assertEquals(5_000, r.fiadoCentavos());
        assertEquals(50_900, r.esperadoCentavos());

        Abono a = caja.fiado.abonar(mary, 2_000, MetodoPago.EFECTIVO);
        assertEquals(3_000, a.debeCentavos());
        caja.fiado.abonar(mary, 1_000, MetodoPago.TRANSFERENCIA);
        r = caja.turnos.resumen();
        assertEquals(2_000, r.abonosEfectivoCentavos());
        assertEquals(1_000, r.abonosOtrosCentavos());
        assertEquals(0, r.entradasCentavos(), "Los abonos van en su renglón");
        assertEquals(52_900, r.esperadoCentavos());
        assertEquals(52_900, caja.dinero.efectivoEnCaja());

        assertThrows(ValidacionException.class, () -> caja.fiado.abonar(mary, 2_001, MetodoPago.EFECTIVO), "Más de lo que debe");
        assertThrows(ValidacionException.class, () -> caja.fiado.abonar(mary, 100, MetodoPago.FIADO));

        Sesion.iniciar(caja.jefe, null);
        LocalDate hoy = LocalDate.of(2026, 12, 1);
        var dinero = caja.reportes.dinero(new Periodo(hoy, hoy, null));
        assertEquals(5_900 - 2 * 1_475, dinero.gananciaCentavos(), "La venta cuenta una sola vez");
        assertEquals(0, dinero.otrosIngresosCentavos());
        assertEquals(2_000, dinero.porCobrarCentavos());
    }

    @Test
    void pasarDelLimitePideAlJefeYNoSeFiaAQuienNoAutorizo() {
        vender(3, 8_850);
        caja.ventas.agregar(ticket, caja.leche, Unidad.MIL);
        List<Pago> fiado = List.of(pago(MetodoPago.FIADO, 2_950));
        assertThrows(FiadoService.LimiteFiadoException.class, () -> caja.ventas.cobrar(ticket, fiado, mary, null));
        assertEquals(8_850, debe(), "No se guardó nada");
        assertFalse(ticket.vacio());
        caja.ventas.cobrar(ticket, fiado, mary, caja.autorizar(Operacion.FIAR_DE_MAS));
        assertEquals(11_800, debe());

        Sesion.iniciar(caja.jefe, null);
        Contacto luis = caja.clientes.crear("Luis", "", "");
        Sesion.iniciar(caja.ana, null);
        caja.ventas.agregar(ticket, caja.leche, Unidad.MIL);
        assertThrows(ValidacionException.class, () -> caja.ventas.cobrar(ticket, fiado, luis.id(),
                caja.autorizar(Operacion.FIAR_DE_MAS)), "El jefe no autorizó fiarle");
        assertThrows(ValidacionException.class, () -> caja.ventas.cobrar(ticket, fiado, null, null), "Falta el cliente");
        assertThrows(ValidacionException.class, () -> VentaService.calcularCobro(2_950, List.of(pago(MetodoPago.FIADO, 3_000))),
                "No se fía más de lo que se llevó");
        assertThrows(ValidacionException.class, () -> VentaService.calcularCobro(2_950,
                List.of(pago(MetodoPago.FIADO, 1_000), pago(MetodoPago.FIADO, 1_000))));
        // Sin permiso, ni fiar ni ver cuentas
        caja.datos.permisosConcedidos.guardar(caja.ana.id(), java.util.Set.of());
        assertThrows(ValidacionException.class, () -> caja.ventas.cobrar(ticket, fiado, mary, null));
        assertThrows(ValidacionException.class, () -> caja.fiado.cuentas());
    }

    @Test
    void laDevolucionPrimeroBajaLaDeudaYElRestoSeEntrega() {
        long folio = vender(2, 5_000); // 9.00 en efectivo
        long linea = caja.devoluciones.buscar(folio).lineas().get(0).lineaId();
        assertEquals(new Reembolso(2_950, 2_950, "Doña Mary"), caja.devoluciones.calcularReembolso(folio, Map.of(linea, Unidad.MIL)));
        caja.devoluciones.devolver(folio, Map.of(linea, Unidad.MIL), caja.autorizar(Operacion.DEVOLUCION));
        assertEquals(2_050, debe());
        assertEquals(0, caja.turnos.resumen().devolucionesCentavos(), "No salió dinero");

        // La otra: solo quedan 20.50 fiados de esa venta; abonó 10.00, así que baja 10.50 y se entregan 19.00
        var visto = caja.devoluciones.calcularReembolso(folio, Map.of(linea, Unidad.MIL));
        assertEquals(new Reembolso(2_950, 2_050, "Doña Mary"), visto);
        caja.fiado.abonar(mary, 1_000, MetodoPago.EFECTIVO);
        assertThrows(DevolucionService.ReembolsoDesactualizadoException.class, () -> caja.devoluciones.devolver(folio,
                Map.of(linea, Unidad.MIL), visto, caja.autorizar(Operacion.DEVOLUCION)), "El abono cambió cuánto se entrega");
        caja.devoluciones.devolver(folio, Map.of(linea, Unidad.MIL), caja.autorizar(Operacion.DEVOLUCION));
        assertEquals(0, debe());
        var r = caja.turnos.resumen();
        assertEquals(1_900, r.devolucionesCentavos());
        assertEquals(50_000 + 900 + 1_000 - 1_900, r.esperadoCentavos());

        Sesion.iniciar(caja.jefe, null);
        LocalDate hoy = LocalDate.of(2026, 12, 1);
        var metodos = caja.reportes.generar(new Periodo(hoy, hoy, null)).porMetodo();
        assertEquals(0, metodos.stream().mapToLong(m -> m.montoCentavos()).sum(), "Todo se devolvió");
        assertTrue(metodos.stream().anyMatch(m -> m.metodo().equals("Devoluciones (de lo fiado)") && m.montoCentavos() == -4_000));
    }

    @Test
    void unAbonoSeAnulaConElJefeYNoDespuesDelCorte() {
        vender(2, 5_900);
        caja.fiado.abonar(mary, 2_000, MetodoPago.EFECTIVO);
        var entrada = caja.dinero.delTurno().get(0);
        assertEquals(Concepto.ABONO, entrada.concepto());
        assertThrows(IllegalArgumentException.class, () -> caja.dinero.anular(entrada.id(), caja.autorizar(Operacion.ANULAR_DINERO)));
        caja.fiado.anularAbono(entrada.id(), caja.autorizar(Operacion.ANULAR_DINERO));
        assertEquals(5_900, debe());
        assertEquals(50_000, caja.turnos.resumen().esperadoCentavos());
        assertTrue(caja.fiado.movimientos(mary).get(0).anulado());

        caja.fiado.abonar(mary, 900, MetodoPago.TARJETA);
        long conTarjeta = caja.fiado.movimientos(mary).get(0).dineroId();
        caja.cerrarCaja(50_000);
        assertThrows(ValidacionException.class, () -> caja.fiado.anularAbono(conTarjeta, caja.autorizar(Operacion.ANULAR_DINERO)));
        assertThrows(ValidacionException.class, () -> caja.fiado.abonar(mary, 100, MetodoPago.EFECTIVO), "Caja cerrada");
        assertEquals(4_900, caja.fiado.abonar(mary, 100, MetodoPago.TRANSFERENCIA).debeCentavos());
    }

    @Test
    void soloElJefeCorrigeLoQueDebeYNoSeDesactivaAQuienDebe() {
        assertThrows(ValidacionException.class, () -> caja.fiado.ajustar(mary, 0, 5_000, "libreta"));
        Sesion.iniciar(caja.jefe, null);
        assertEquals(5_000, caja.fiado.ajustar(mary, 0, 5_000, "Lo que debía en la libreta").debeCentavos());
        assertThrows(ValidacionException.class, () -> caja.fiado.ajustar(mary, 0, 1_000, "pantalla vieja"));
        assertThrows(ValidacionException.class, () -> caja.fiado.ajustar(mary, 5_000, 1_000, "  "));
        assertThrows(ValidacionException.class, () -> caja.clientes.cambiarActivo(mary, false));
        caja.fiado.ajustar(mary, 5_000, 0, "Se le perdonó");
        caja.clientes.cambiarActivo(mary, false);
        assertTrue(caja.fiado.cuentas().isEmpty());
        assertEquals(0, caja.turnos.resumen().abonosEfectivoCentavos());
    }
}
