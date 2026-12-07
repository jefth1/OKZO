package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.CajaPrueba;
import com.pos.core.dao.ReglaAlcoholDAO.Horario;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Caja.VentaCobrada;
import com.pos.core.model.Evento;
import com.pos.core.model.Unidad;
import com.pos.core.service.AuthService.Autorizacion;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.session.Sesion;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VentaServiceTest {

    private static final long PIEZA = Unidad.MIL;

    @TempDir
    Path carpeta;

    private CajaPrueba caja;
    private VentaService ventas;
    private Ticket ticket;

    @BeforeEach
    void preparar() {
        caja = new CajaPrueba(carpeta);
        ventas = caja.ventas;
        ticket = new Ticket();
        caja.abrirCaja(50_000);
    }

    @AfterEach
    void cerrarSesion() {
        Sesion.cerrar();
    }

    private static Pago efectivo(long centavos) {
        return new Pago(MetodoPago.EFECTIVO, centavos, "");
    }

    // ---------- Ticket ----------

    @Test
    void escanearElMismoProductoSumaPiezasYElGranelVaEnRenglonesAparte() {
        ventas.agregar(ticket, caja.leche, PIEZA);
        assertEquals(0, ventas.agregar(ticket, caja.leche, PIEZA));
        ventas.agregar(ticket, caja.queso, 350);
        ventas.agregar(ticket, caja.queso, 200);

        assertEquals(3, ticket.renglones().size());
        assertEquals(2 * PIEZA, ticket.renglones().get(0).cantidad());
        assertEquals(2, ticket.piezas());
        assertEquals(2, ticket.renglonesGranel());
        // 2 × $29.50 + 0.350 kg × $180 ($63.00) + 0.200 kg × $180 ($36.00)
        assertEquals(5900 + 6300 + 3600, ticket.totalCentavos());
    }

    @Test
    void cantidadesInvalidasSeRechazan() {
        assertThrows(ValidacionException.class, () -> ventas.agregar(ticket, caja.leche, 1500));
        assertThrows(ValidacionException.class, () -> ventas.agregar(ticket, caja.leche, 1000 * PIEZA));
        assertThrows(ValidacionException.class, () -> ventas.agregar(ticket, caja.queso, 0));
        assertThrows(ValidacionException.class, () -> ventas.agregar(ticket, caja.queso, 100_001));
        ventas.agregar(ticket, caja.leche, 999 * PIEZA);
        assertThrows(ValidacionException.class, () -> ventas.agregar(ticket, caja.leche, PIEZA), "Pasaría de 999");
    }

    @Test
    void elPrecioQuedaCongeladoAlAgregar() {
        ventas.agregar(ticket, caja.leche, PIEZA);
        caja.datos.bd.usar(c -> c.createStatement().executeUpdate(
                "UPDATE productos SET precio_centavos = 3500 WHERE id = " + caja.leche.id()));
        assertEquals(2950, ticket.totalCentavos());
    }

    @Test
    void sinCajaAbiertaNoSeVende() throws Exception {
        caja.cerrarCaja(50_000);
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> ventas.agregar(ticket, caja.leche, PIEZA));
        assertEquals("Abre la caja para empezar a vender.", e.getMessage());
    }

    @Test
    void sinSesionNoSeVende() {
        Sesion.cerrar();
        assertThrows(ValidacionException.class, () -> ventas.agregar(ticket, caja.leche, PIEZA));
    }

    // ---------- Alcohol ----------

    @Test
    void alcoholSoloDentroDelHorario() {
        caja.reloj.poner(LocalDateTime.of(2026, 12, 1, 22, 0));
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> ventas.agregar(ticket, caja.cerveza, PIEZA));
        assertTrue(e.getMessage().contains("de 10:00 a 22:00"), e.getMessage());
        caja.reloj.poner(LocalDateTime.of(2026, 12, 1, 21, 59));
        ventas.agregar(ticket, caja.cerveza, PIEZA);
    }

    @Test
    void enLeySecaNoSeVendeAlcohol() {
        caja.datos.bd.usar(c -> c.createStatement().executeUpdate(
                "INSERT INTO dias_ley_seca (fecha, motivo) VALUES ('2026-12-01', 'Elecciones')"));
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> ventas.agregar(ticket, caja.cerveza, PIEZA));
        assertTrue(e.getMessage().contains("ley seca (Elecciones)"), e.getMessage());
        ventas.agregar(ticket, caja.leche, PIEZA); // lo demás sí se vende
    }

    @Test
    void horarioQueCruzaLaMedianoche() {
        Horario noche = new Horario(LocalTime.of(18, 0), LocalTime.of(2, 0));
        assertTrue(ReglaAlcoholService.dentroDelHorario(noche, LocalTime.of(23, 30)));
        assertTrue(ReglaAlcoholService.dentroDelHorario(noche, LocalTime.of(1, 59)));
        assertFalse(ReglaAlcoholService.dentroDelHorario(noche, LocalTime.of(2, 0)));
        assertFalse(ReglaAlcoholService.dentroDelHorario(noche, LocalTime.of(12, 0)));
        Horario igual = new Horario(LocalTime.NOON, LocalTime.NOON);
        assertFalse(ReglaAlcoholService.dentroDelHorario(igual, LocalTime.NOON), "Inicio = fin: sin venta");
    }

    @Test
    void elAlcoholSeValidaOtraVezAlCobrar() {
        caja.reloj.poner(LocalDateTime.of(2026, 12, 1, 21, 58));
        ventas.agregar(ticket, caja.cerveza, 2 * PIEZA);
        caja.reloj.poner(LocalDateTime.of(2026, 12, 1, 22, 1));
        assertThrows(ValidacionException.class, () -> ventas.cobrar(ticket, List.of(efectivo(5000))));
        assertFalse(ticket.vacio(), "El ticket se conserva para quitar la cerveza");
        assertEquals(48 * PIEZA, caja.existencia(caja.cerveza), "No se descontó nada");
    }

    // ---------- Cobro ----------

    @Test
    void cobroEnEfectivoConCambioFolioYExistencias() {
        ventas.agregar(ticket, caja.leche, 2 * PIEZA);
        ventas.agregar(ticket, caja.queso, 350);
        VentaCobrada v = ventas.cobrar(ticket, List.of(efectivo(20_000)));

        assertEquals(1, v.folio());
        assertEquals(12_200, v.totalCentavos());
        assertEquals(7_800, v.cambioCentavos());
        assertTrue(ticket.vacio());
        assertEquals(18 * PIEZA, caja.existencia(caja.leche));
        assertEquals(5 * PIEZA - 350, caja.existencia(caja.queso));

        ventas.agregar(ticket, caja.leche, PIEZA);
        assertEquals(2, ventas.cobrar(ticket, List.of(efectivo(2950))).folio(), "Folio consecutivo");
        assertEquals(2, ventas.ventasDelTurno().size());
    }

    @Test
    void pagoCombinadoTarjetaYEfectivo() {
        ventas.agregar(ticket, caja.leche, 4 * PIEZA); // $118.00
        VentaCobrada v = ventas.cobrar(ticket, List.of(
                new Pago(MetodoPago.TARJETA, 10_000, "4242"), efectivo(2_000)));
        assertEquals(200, v.cambioCentavos());
        assertEquals("Efectivo, Tarjeta", ventas.ventasDelTurno().get(0).metodos());
    }

    @Test
    void reglasDeLosPagos() {
        assertThrows(ValidacionException.class, () -> VentaService.calcularCambio(10_000, List.of()));
        assertThrows(ValidacionException.class, () -> VentaService.calcularCambio(10_000,
                List.of(new Pago(MetodoPago.TARJETA, 10_001, ""))), "La tarjeta no da cambio");
        assertThrows(ValidacionException.class, () -> VentaService.calcularCambio(10_000, List.of(efectivo(9_999))));
        assertThrows(ValidacionException.class, () -> VentaService.calcularCambio(10_000, List.of(efectivo(0))));
        assertEquals(0, VentaService.calcularCambio(10_000, List.of(new Pago(MetodoPago.TRANSFERENCIA, 10_000, "F1"))));
        assertEquals(5_000, VentaService.calcularCambio(10_000,
                List.of(new Pago(MetodoPago.TRANSFERENCIA, 5_000, ""), efectivo(10_000))));
    }

    @Test
    void sinStockSuficienteSiSeVendeYQuedaNegativo() {
        ventas.agregar(ticket, caja.leche, 25 * PIEZA);
        ventas.cobrar(ticket, List.of(efectivo(100_000)));
        assertEquals(-5 * PIEZA, caja.existencia(caja.leche));
    }

    // ---------- Pausar y reanudar ----------

    @Test
    void pausarYReanudar() {
        ventas.agregar(ticket, caja.leche, 3 * PIEZA);
        ventas.pausar(ticket, "Señora del 5");
        assertTrue(ticket.vacio());
        assertEquals("Señora del 5", ventas.pausadas().get(0).nota());

        ventas.agregar(ticket, caja.queso, 500);
        long id = ventas.pausadas().get(0).id();
        assertThrows(ValidacionException.class, () -> ventas.reanudar(ticket, id), "Primero se pausa la actual");

        ventas.pausar(ticket, "");
        ventas.reanudar(ticket, id);
        assertEquals(3 * PIEZA, ticket.renglones().get(0).cantidad());
        assertEquals(1, ventas.pausadas().size());
        assertThrows(ValidacionException.class, () -> ventas.reanudar(new Ticket(), id), "Ya no está en pausa");
    }

    @Test
    void noSePuedeHacerElCorteConVentasEnPausa() {
        ventas.agregar(ticket, caja.leche, PIEZA);
        ventas.pausar(ticket, "");
        ValidacionException e = assertThrows(ValidacionException.class, () -> caja.cerrarCaja(50_000));
        assertTrue(e.getMessage().contains("1 venta en pausa"), e.getMessage());
    }

    // ---------- Cancelar y bitácora ----------

    @Test
    void cancelarExigeAutorizacionDeUnSoloUsoYQuedaEnBitacora() {
        ventas.agregar(ticket, caja.leche, PIEZA);
        Autorizacion a = caja.autorizar(Operacion.CANCELAR_VENTA);
        ventas.cancelar(ticket, a);
        assertTrue(ticket.vacio());
        assertEquals(Evento.VENTA_CANCELADA, caja.datos.bitacora.ultimos(1).get(0).evento());
        assertEquals(caja.ana.id(), caja.datos.bitacora.ultimos(1).get(0).usuarioId());
        assertEquals(caja.jefe.id(), caja.datos.bitacora.ultimos(1).get(0).autorizoId(), "Jefe por id");

        ventas.agregar(ticket, caja.leche, PIEZA);
        assertThrows(ValidacionException.class, () -> ventas.cancelar(ticket, a), "Ya se usó");
    }

    @Test
    void unaAutorizacionVencidaNoSirve() {
        ventas.agregar(ticket, caja.leche, PIEZA);
        Autorizacion a = caja.autorizar(Operacion.CANCELAR_VENTA);
        caja.reloj.avanzar(Autorizacion.VIGENCIA); // vence justo a los 2 minutos
        assertThrows(ValidacionException.class, () -> ventas.cancelar(ticket, a));
        assertFalse(ticket.vacio());
    }

    @Test
    void unaAutorizacionDadaAntesDeCambiarLaContrasenaDelJefeYaNoVale() {
        ventas.agregar(ticket, caja.leche, PIEZA);
        Autorizacion vieja = caja.autorizar(Operacion.CANCELAR_VENTA);
        // El jefe cambia su contraseña (sube su versión de acceso) antes de que se use la autorización
        caja.datos.usuarios.cambiarSecreto(caja.jefe.id(), Secretos.hashear("jamaica2027"));
        ValidacionException e = assertThrows(ValidacionException.class, () -> ventas.cancelar(ticket, vieja));
        assertTrue(e.getMessage().contains("ya no es válida"), e.getMessage());
        assertFalse(ticket.vacio());
        ventas.cancelar(ticket, caja.auth.autorizarJefe("jamaica2027", Operacion.CANCELAR_VENTA));
        assertTrue(ticket.vacio());
    }

    @Test
    void unaAutorizacionDeUnJefeDesactivadoYReactivadoYaNoVale() {
        ventas.agregar(ticket, caja.leche, PIEZA);
        Autorizacion vieja = caja.autorizar(Operacion.CANCELAR_VENTA);
        caja.datos.usuarios.cambiarActivo(caja.jefe.id(), false);
        caja.datos.usuarios.cambiarActivo(caja.jefe.id(), true); // activo otra vez, pero con otra versión de acceso
        assertThrows(ValidacionException.class, () -> ventas.cancelar(ticket, vieja));
        assertFalse(ticket.vacio());
    }

    @Test
    void elJefeVendeEnSuCajaYCancelaConfirmandoSinContrasena() {
        Sesion.iniciar(caja.jefe, null, caja.datos.usuarios.versionSesion(caja.jefe.id()));
        ventas.agregar(ticket, caja.leche, PIEZA);
        Autorizacion propia = caja.auth.confirmarComoJefe(Operacion.CANCELAR_VENTA);
        assertTrue(propia.propia());
        assertEquals(caja.jefe.id(), propia.jefe().id());
        ventas.cancelar(ticket, propia);
        assertTrue(ticket.vacio());
        var registro = caja.datos.bitacora.ultimos(1).get(0);
        assertEquals(Evento.VENTA_CANCELADA, registro.evento());
        assertEquals(caja.jefe.id(), registro.usuarioId(), "Quien cancela es el jefe");
        assertEquals(caja.jefe.id(), registro.autorizoId());
        assertTrue(registro.detalle().endsWith("confirmó el jefe en sesión"), registro.detalle());
        // Su venta queda a su nombre
        ventas.agregar(ticket, caja.leche, PIEZA);
        VentaCobrada v = ventas.cobrar(ticket, List.of(efectivo(2950)));
        assertEquals(Integer.valueOf(caja.jefe.id()), caja.datos.bd.<Integer>usar(c -> {
            try (var ps = c.prepareStatement("SELECT usuario_id FROM ventas WHERE folio = ?")) {
                ps.setLong(1, v.folio());
                try (var rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getInt(1);
                }
            }
        }));
    }

    @Test
    void unaDevolucionNoSeConfirmaSinContrasenaNiSiendoJefe() {
        Sesion.iniciar(caja.jefe, null);
        assertThrows(IllegalArgumentException.class, () -> caja.auth.confirmarComoJefe(Operacion.DEVOLUCION));
        assertFalse(Operacion.DEVOLUCION.confirmablePorElJefe());
        assertTrue(Operacion.CANCELAR_VENTA.confirmablePorElJefe());
        assertTrue(Operacion.CANCELAR_PAUSADA.confirmablePorElJefe());
    }

    @Test
    void unCajeroNoPuedeConfirmarComoJefeNiUsarUnaConfirmacionAjena() {
        // Ana (cajera) no puede emitirla
        assertThrows(ValidacionException.class, () -> caja.auth.confirmarComoJefe(Operacion.CANCELAR_VENTA));
        // La que emitió el jefe no sirve en otra sesión (ni siquiera la misma persona al volver a entrar)
        Sesion.iniciar(caja.jefe, null);
        Autorizacion propia = caja.auth.confirmarComoJefe(Operacion.CANCELAR_VENTA);
        Sesion.iniciar(caja.ana, null);
        ventas.agregar(ticket, caja.leche, PIEZA);
        assertThrows(ValidacionException.class, () -> ventas.cancelar(ticket, propia));
        assertFalse(ticket.vacio());
    }

    @Test
    void cancelarUnaVentaPausada() {
        ventas.agregar(ticket, caja.leche, PIEZA);
        long id = ventas.pausar(ticket, "Se fue");
        ventas.cancelarPausada(id, caja.autorizar(Operacion.CANCELAR_PAUSADA));
        assertTrue(ventas.pausadas().isEmpty());
    }

    @Test
    void quitarYReducirQuedanEnBitacora() {
        ventas.agregar(ticket, caja.leche, 3 * PIEZA);
        ventas.agregar(ticket, caja.queso, 500);
        ventas.cambiarCantidad(ticket, 0, PIEZA);
        assertTrue(caja.datos.bitacora.ultimos(1).get(0).detalle().contains("de 3 a 1"));
        ventas.quitar(ticket, 1);
        assertEquals(Evento.LINEA_QUITADA, caja.datos.bitacora.ultimos(1).get(0).evento());
        assertTrue(caja.datos.bitacora.ultimos(1).get(0).detalle().contains("Queso fresco (0.500 kg"));
        assertEquals(1, ticket.renglones().size());
    }
}
