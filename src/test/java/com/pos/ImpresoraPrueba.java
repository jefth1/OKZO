package com.pos;

import com.pos.core.impresion.Impresora;
import com.pos.core.impresion.LineaTicket;
import com.pos.core.model.AjustesTicket;
import com.pos.core.service.ValidacionException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Impresora de mentira: guarda lo que se le manda, o falla como una apagada. */
public final class ImpresoraPrueba implements Impresora {

    public static final String NOMBRE = "Térmica de prueba";

    /** Cada ticket impreso, como texto. */
    public final List<String> tickets = new ArrayList<>();
    /** Con qué ajustes se imprimió lo último (papel, logo…). */
    public AjustesTicket ultimo;
    public int vecesCajon;
    public boolean apagada;

    @Override
    public List<String> disponibles() {
        return List.of(NOMBRE, "Oficina");
    }

    @Override
    public void imprimir(AjustesTicket ajustes, List<LineaTicket> lineas, boolean abrirCajon) {
        if (apagada) {
            throw new ValidacionException("La impresora no recibió el ticket.");
        }
        if (!lineas.isEmpty()) {
            ultimo = ajustes;
            tickets.add(lineas.stream().map(LineaTicket::texto).collect(Collectors.joining("\n")));
        }
        vecesCajon += abrirCajon ? 1 : 0;
    }
}
