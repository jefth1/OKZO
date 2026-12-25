package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.CajaPrueba;
import com.pos.ImpresoraPrueba;
import com.pos.core.model.AjustesTicket;
import com.pos.core.model.AjustesTicket.Papel;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Unidad;
import com.pos.core.session.Sesion;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Ticket impreso: qué dice, cuándo se imprime y qué pasa si la impresora falla (1.2.0). */
class TicketServiceTest {

    @TempDir
    Path carpeta;
    private CajaPrueba caja;
    private final Ticket ticket = new Ticket();

    @BeforeEach
    void preparar() {
        caja = new CajaPrueba(carpeta);
        caja.datos.permisosConcedidos.guardar(caja.ana.id(), com.pos.core.model.Permiso.porOmision());
        caja.abrirCaja(0);
    }

    @AfterEach
    void cerrar() {
        Sesion.cerrar();
    }

    private void configurar(Papel papel, boolean automatico, boolean cajon) {
        Sesion.iniciar(caja.jefe, null);
        caja.tienda.cambiarNombre("Abarrotes Mary");
        caja.tickets.guardar(new AjustesTicket(ImpresoraPrueba.NOMBRE, papel, automatico, cajon, false, null, true,
                "Av. Hidalgo 123, Tampico\n\n  Tel. 833 123 4567  ", "¡Gracias por su compra!"));
        Sesion.iniciar(caja.ana, null);
    }

    private long vender(MetodoPago metodo, long monto) {
        caja.ventas.agregar(ticket, caja.leche, 2 * Unidad.MIL);
        caja.ventas.agregar(ticket, caja.queso, 350);
        return caja.ventas.cobrar(ticket, List.of(new Pago(metodo, monto, ""))).folio();
    }

    @Test
    void elTicketCabeEnElPapelYCuadraConLaVenta() {
        configurar(Papel.MM58, true, true);
        long folio = vender(MetodoPago.EFECTIVO, 20_000);
        assertTrue(caja.tickets.alCobrar(folio));
        assertEquals(1, caja.impresora.vecesCajon);
        assertEquals("""
                Abarrotes Mary
                    Av. Hidalgo 123, Tampico
                       Tel. 833 123 4567
                --------------------------------
                Folio 1         01/12/2026 12:00
                Atendió: Ana López
                --------------------------------
                Leche entera 1 L
                  2 x $29.50              $59.00
                Queso fresco
                  0.350 kg x $180.00      $63.00
                --------------------------------
                TOTAL                    $122.00
                Efectivo                 $200.00
                Cambio                    $78.00

                    ¡Gracias por su compra!
                 Este ticket no es una factura""", caja.impresora.tickets.get(0));

        // Todo cabe también en el papel ancho, con nombres largos
        configurar(Papel.MM80, true, false);
        caja.ventas.agregar(ticket, caja.producto("99", "Detergente en polvo para ropa blanca y de color, bolsa de 5 kg con aroma",
                Unidad.PIEZA, 18_900, 5, false), Unidad.MIL);
        caja.tickets.alCobrar(caja.ventas.cobrar(ticket, List.of(new Pago(MetodoPago.TARJETA, 18_900, "1234"))).folio());
        assertTrue(caja.impresora.tickets.get(1).lines().allMatch(l -> l.length() <= 48), caja.impresora.tickets.get(1));
        assertEquals(1, caja.impresora.vecesCajon, "Con tarjeta no se abre el cajón");
    }

    @Test
    void sinImpresoraNoSeImprimeYSiFallaLaVentaQueda() {
        long folio = vender(MetodoPago.EFECTIVO, 12_200);
        assertFalse(caja.tickets.alCobrar(folio), "Como en la 1.1.0");
        assertThrows(ValidacionException.class, () -> caja.tickets.imprimirVenta(folio, true));

        configurar(Papel.MM80, false, false);
        assertFalse(caja.tickets.alCobrar(folio), "Solo cuando se pide");
        assertTrue(caja.impresora.tickets.isEmpty());
        caja.tickets.imprimirVenta(folio, true);
        assertTrue(caja.impresora.tickets.get(0).contains("\nCopia\n"));

        caja.impresora.apagada = true;
        assertThrows(ValidacionException.class, () -> caja.tickets.imprimirVenta(folio, true));
        assertEquals(1, caja.turnos.resumen().numeroVentas());
    }

    @Test
    void loFiadoYElAbonoDicenCuantoDebe() {
        Sesion.iniciar(caja.jefe, null);
        long mary = caja.fiado.guardarCliente(() -> caja.clientes.crear("Doña Mary", "", ""), true, null).id();
        configurar(Papel.MM58, true, true);
        caja.ventas.agregar(ticket, caja.leche, Unidad.MIL);
        long folio = caja.ventas.cobrar(ticket, List.of(new Pago(MetodoPago.FIADO, 2_950, "Doña Mary")), mary, null).folio();
        caja.tickets.alCobrar(folio);
        String t = caja.impresora.tickets.get(0);
        assertTrue(t.contains("Fiado                     $29.50"), t);
        assertTrue(t.contains("Fiado a: Doña Mary\nQuedó debiendo            $29.50"), t);
        assertTrue(t.contains("Firma"), t);
        assertEquals(0, caja.impresora.vecesCajon);

        caja.tickets.alAbonar(caja.fiado.abonar(mary, 950, MetodoPago.EFECTIVO).movimientoId());
        t = caja.impresora.tickets.get(1);
        assertTrue(t.contains("Debía                     $29.50\nAbonó                      $9.50\nQueda debiendo            $20.00"), t);
        assertEquals(1, caja.impresora.vecesCajon);
    }

    @Test
    void soloElJefeConfiguraYSeValidaLoEscrito() {
        AjustesTicket a = new AjustesTicket(null, Papel.HOJA, true, true, true, null, false, "a\nb\nc\nd\ne", "");
        assertThrows(ValidacionException.class, () -> caja.tickets.guardar(
                new AjustesTicket(null, Papel.HOJA, true, true, true, null, false, "", "")), "Ana no es jefe");
        Sesion.iniciar(caja.jefe, null);
        assertThrows(ValidacionException.class, () -> caja.tickets.guardar(a), "Cinco renglones");
        AjustesTicket guardado = caja.tickets.guardar(new AjustesTicket(" ", Papel.HOJA, true, true, true, null, false, "", ""));
        assertFalse(guardado.hayImpresora());
        assertTrue(guardado.conNombre(), "Sin logo, el nombre siempre va");
        assertFalse(guardado.abreCajon(), "Una impresora normal no abre el cajón");
        assertThrows(ValidacionException.class, () -> caja.tickets.imprimirPrueba(guardado), "Falta la impresora");
    }

    /** 1.2.1: el logo sale en todo lo que se imprime y puede ir en lugar del nombre. */
    @Test
    void elLogoVaEnLosTicketsYPuedeSustituirAlNombre() throws Exception {
        Path imagen = com.pos.LogoPrueba.escribir(carpeta.resolve("logo.png"));
        assertThrows(ValidacionException.class, () -> caja.tickets.leerLogo(imagen), "Ana no es jefe");
        Sesion.iniciar(caja.jefe, null);
        var logo = caja.tickets.leerLogo(imagen);
        AjustesTicket a = new AjustesTicket(ImpresoraPrueba.NOMBRE, Papel.MM80, true, false, false, logo, false, "Tel. 833", "");
        caja.tickets.guardar(a);
        assertEquals(a, caja.tickets.ajustes(), "Se guarda completo en la base");
        caja.tienda.cambiarNombre("Abarrotes Mary");
        Sesion.iniciar(caja.ana, null);
        caja.tickets.alCobrar(vender(MetodoPago.EFECTIVO, 12_200));
        assertEquals(logo, caja.impresora.ultimo.logo());
        assertFalse(caja.impresora.tickets.get(0).contains("Abarrotes Mary"), "El logo ya trae el nombre");

        Sesion.iniciar(caja.jefe, null);
        AjustesTicket sinLogo = caja.tickets.guardar(new AjustesTicket(ImpresoraPrueba.NOMBRE, Papel.MM80, true, false, false, null,
                false, "", ""));
        assertEquals(sinLogo, caja.tickets.ajustes());
        assertTrue(caja.tickets.muestra(sinLogo).get(0).texto().contains("Abarrotes Mary"), "Al quitarlo regresa el nombre");
    }

    /** Al cobrar: F1 imprime y F2 no, diga lo que diga Configuración; el cajón se abre igual. */
    @Test
    void elCajeroDecideSiSeImprimeYLaNotaSaleAlFinal() {
        configurar(Papel.MM58, true, true);
        caja.ventas.agregar(ticket, caja.leche, Unidad.MIL);
        long folio = caja.ventas.cobrar(ticket, List.of(new Pago(MetodoPago.EFECTIVO, 2950, "")), null, null,
                "Llevar a Hidalgo 12").folio();
        assertFalse(caja.tickets.alCobrar(folio, false));
        assertEquals(1, caja.impresora.vecesCajon);
        assertFalse(caja.impresora.tickets.stream().anyMatch(t -> t.contains("Leche")), "Solo se registró");
        configurar(Papel.MM58, false, false);
        assertTrue(caja.tickets.alCobrar(folio, true));
        String impreso = caja.impresora.tickets.get(caja.impresora.tickets.size() - 1);
        assertTrue(impreso.contains("Nota: Llevar a Hidalgo 12"), impreso);
    }
}
