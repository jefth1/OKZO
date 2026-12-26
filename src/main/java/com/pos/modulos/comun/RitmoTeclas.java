package com.pos.modulos.comun;

import java.util.ArrayList;
import java.util.List;

/**
 * Distingue al lector de códigos de una mano. Para la computadora los dos son un teclado; la diferencia es el ritmo: el
 * lector manda todas sus teclas de corrido, mucho más rápido de lo que alguien puede teclear.
 */
public final class RitmoTeclas {

    /** Entre dos teclas de una mano pasa más que esto; entre dos del lector, menos. */
    static final long LECTOR_MS = 60;
    /** Teclas de corrido desde las que seguro fue el lector: nadie teclea tantas a ese ritmo. */
    public static final int CODIGO = 6;

    private final List<Long> marcas = new ArrayList<>();

    /** Lo que siga es otra cosa (se vació el campo, empezó otro número). */
    public void reiniciar() {
        marcas.clear();
    }

    /** Llegó una tecla. */
    public void tecla() {
        tecla(ahora());
    }

    void tecla(long milisegundos) {
        marcas.add(milisegundos);
    }

    /** Cuántas teclas van; si no son las letras del texto, algo se borró o se pegó y el ritmo ya no dice nada. */
    public int cuantas() {
        return marcas.size();
    }

    /** Cuántas teclas del final llegaron de corrido (1 = la última llegó sola; 0 = no hay ninguna). */
    public int deCorrido() {
        int n = Math.min(1, marcas.size());
        for (int i = marcas.size() - 1; i > 0 && marcas.get(i) - marcas.get(i - 1) < LECTOR_MS; i--) {
            n++;
        }
        return n;
    }

    /** ¿Lo que llega en este momento viene pegado a la última tecla? El lector manda su Enter así. */
    public boolean sigueDeCorrido() {
        return !marcas.isEmpty() && ahora() - marcas.get(marcas.size() - 1) < LECTOR_MS;
    }

    private static long ahora() {
        return System.nanoTime() / 1_000_000;
    }
}
