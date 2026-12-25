package com.pos.core.service;

import com.pos.core.impresion.LineaTicket;
import com.pos.core.impresion.LineaTicket.Estilo;
import com.pos.core.model.AjustesTicket;
import com.pos.core.model.Caja.LineaVendida;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Caja.VentaDetalle;
import com.pos.core.model.Fiado.Movimiento;
import com.pos.core.model.Unidad;
import com.pos.core.util.Dinero;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Acomoda el ticket de una venta, o el recibo de un abono, al ancho del papel. No sabe de impresoras ni de la base. */
final class TextoTicket {

    private static final DateTimeFormatter GUARDADA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter IMPRESA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final List<LineaTicket> lineas = new ArrayList<>();
    private final int ancho;

    private TextoTicket(int ancho) {
        this.ancho = ancho;
    }

    /**
     * @param cuenta lo que se le cargó al cliente si la venta fue fiada (con lo que quedó debiendo), o null
     * @param quien  el cliente al que se le fió, o null
     * @param copia  se está reimprimiendo
     * @param nota   lo que anotó el cajero al cobrar, o vacío
     */
    static List<LineaTicket> deVenta(AjustesTicket a, String tienda, VentaDetalle v, Movimiento cuenta, String quien,
                                     boolean copia, String nota) {
        TextoTicket t = new TextoTicket(a.papel().letras());
        t.encabezado(a, tienda);
        t.par("Folio " + v.folio(), fecha(v.cobradaEn()), Estilo.NORMAL);
        t.parrafo("Atendió: " + v.cajero());
        if (copia) {
            t.parrafo("Copia");
        }
        t.raya();
        long devuelto = 0;
        for (LineaVendida l : v.lineas()) {
            boolean una = l.unidad() == Unidad.PIEZA && l.cantidad() == Unidad.MIL;
            if (una) {
                t.concepto(l.nombre(), Dinero.formato(l.importeCentavos()));
            } else {
                t.parrafo(l.nombre());
                t.par("  " + l.unidad().formato(l.cantidad()) + " x " + Dinero.formato(l.precioUnitarioCentavos()),
                        Dinero.formato(l.importeCentavos()), Estilo.NORMAL);
            }
            if (l.cantidadDevuelta() > 0) {
                t.par("  Devuelto: " + l.unidad().formato(l.cantidadDevuelta()),
                        "-" + Dinero.formato(l.importeDevueltoCentavos()), Estilo.NORMAL);
            }
            devuelto += l.importeDevueltoCentavos();
        }
        t.raya();
        t.par("TOTAL", Dinero.formato(v.totalCentavos()), Estilo.FUERTE);
        for (Pago p : v.pagos()) {
            t.par(p.metodo().etiqueta(), Dinero.formato(p.montoCentavos()), Estilo.NORMAL);
        }
        if (v.cambioCentavos() > 0) {
            t.par("Cambio", Dinero.formato(v.cambioCentavos()), Estilo.FUERTE);
        }
        if (devuelto > 0) {
            t.par("Devuelto", "-" + Dinero.formato(devuelto), Estilo.FUERTE);
        }
        if (cuenta != null) {
            t.vacia();
            t.parrafo("Fiado a: " + quien);
            t.par("Quedó debiendo", Dinero.formato(cuenta.quedoCentavos()), Estilo.FUERTE);
            t.vacia();
            t.vacia();
            t.centrado("_".repeat(Math.min(28, t.ancho)));
            t.centrado("Firma");
        }
        if (!nota.isBlank()) {
            t.vacia();
            t.parrafo("Nota: " + nota);
        }
        t.pie(a);
        return t.lineas;
    }

    static List<LineaTicket> deAbono(AjustesTicket a, String tienda, Movimiento m, String cliente) {
        TextoTicket t = new TextoTicket(a.papel().letras());
        long abono = -m.montoCentavos();
        t.encabezado(a, tienda);
        t.par("Recibo de abono", fecha(m.fecha()), Estilo.NORMAL);
        t.parrafo("Cliente: " + cliente);
        t.parrafo("Recibió: " + m.usuario());
        t.raya();
        t.par("Debía", Dinero.formato(m.quedoCentavos() + abono), Estilo.NORMAL);
        t.par("Abonó" + (m.metodo() == null || m.metodo() == MetodoPago.EFECTIVO ? ""
                : " (" + m.metodo().etiqueta().toLowerCase() + ")"), Dinero.formato(abono), Estilo.FUERTE);
        t.par("Queda debiendo", Dinero.formato(m.quedoCentavos()), Estilo.FUERTE);
        t.pie(a);
        return t.lineas;
    }

    // ---------- Partes ----------

    private void encabezado(AjustesTicket a, String tienda) {
        if (a.conNombre()) {
            partir(tienda, ancho / 2).forEach(l -> lineas.add(new LineaTicket(l, Estilo.TITULO)));
        }
        a.encabezado().lines().forEach(this::centrado);
        raya();
    }

    private void pie(AjustesTicket a) {
        vacia();
        a.pie().lines().forEach(this::centrado);
        centrado("Este ticket no es una factura");
    }

    private static String fecha(String guardada) {
        return LocalDateTime.parse(guardada, GUARDADA).format(IMPRESA);
    }

    // ---------- Acomodo ----------

    private void vacia() {
        lineas.add(new LineaTicket("", Estilo.NORMAL));
    }

    private void raya() {
        lineas.add(new LineaTicket("-".repeat(ancho), Estilo.NORMAL));
    }

    private void parrafo(String texto) {
        partir(texto, ancho).forEach(l -> lineas.add(new LineaTicket(l, Estilo.NORMAL)));
    }

    private void centrado(String texto) {
        partir(texto, ancho).forEach(l -> lineas.add(new LineaTicket(" ".repeat((ancho - l.length()) / 2) + l, Estilo.NORMAL)));
    }

    /** Texto a la izquierda y monto a la derecha; si no caben juntos, el monto baja. */
    private void par(String izquierda, String derecha, Estilo estilo) {
        if (izquierda.length() + 1 + derecha.length() > ancho) {
            partir(izquierda, ancho).forEach(l -> lineas.add(new LineaTicket(l, estilo)));
            lineas.add(new LineaTicket(" ".repeat(Math.max(0, ancho - derecha.length())) + derecha, estilo));
            return;
        }
        lineas.add(new LineaTicket(izquierda + " ".repeat(ancho - izquierda.length() - derecha.length()) + derecha, estilo));
    }

    /** Nombre largo en varios renglones, con el importe al final del último. */
    private void concepto(String nombre, String importe) {
        List<String> partes = partir(nombre, ancho - importe.length() - 1);
        for (int i = 0; i < partes.size() - 1; i++) {
            lineas.add(new LineaTicket(partes.get(i), Estilo.NORMAL));
        }
        par(partes.get(partes.size() - 1), importe, Estilo.NORMAL);
    }

    /** Corta por palabras; una palabra más larga que el papel se corta donde cae. */
    static List<String> partir(String texto, int ancho) {
        List<String> partes = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        for (String palabra : texto.trim().split("\\s+")) {
            if (!actual.isEmpty() && actual.length() + 1 + palabra.length() > ancho) {
                partes.add(actual.toString());
                actual.setLength(0);
            }
            String resto = palabra;
            while (resto.length() > ancho) {
                partes.add(resto.substring(0, ancho));
                resto = resto.substring(ancho);
            }
            actual.append(actual.isEmpty() ? "" : " ").append(resto);
        }
        partes.add(actual.toString());
        return partes;
    }
}
