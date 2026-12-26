package com.pos.modulos.trabajador;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Un número tecleado y enseguida el lector: qué es cantidad y qué es código. */
class CantidadTecleadaTest {

    /** Tiempos de cada letra a partir de las pausas entre ellas, en milisegundos. */
    private static List<Long> conPausas(long... pausas) {
        List<Long> t = new ArrayList<>(List.of(1_000L));
        for (long p : pausas) {
            t.add(t.get(t.size() - 1) + p);
        }
        return t;
    }

    private static long[] lector(int letras, long... antes) {
        long[] r = java.util.Arrays.copyOf(antes, antes.length + letras - 1);
        java.util.Arrays.fill(r, antes.length, r.length, 8);
        return r;
    }

    @Test
    void seSeparaLaCantidadDelCodigoQueMandaElLector() {
        assertEquals(1, CajaController.digitosDeCantidad(conPausas(lector(13, 300))), "6 y luego un código de 13");
        assertEquals(2, CajaController.digitosDeCantidad(conPausas(lector(13, 140, 250))), "12 y luego un código");
        assertEquals(3, CajaController.digitosDeCantidad(conPausas(lector(8, 140, 150, 250))));
    }

    @Test
    void unCodigoSoloSeQuedaEntero() {
        assertEquals(0, CajaController.digitosDeCantidad(conPausas(lector(13))), "Todo del lector");
        assertEquals(0, CajaController.digitosDeCantidad(conPausas(150, 160, 140, 170, 150, 160, 140, 150)), "Todo a mano");
        assertEquals(0, CajaController.digitosDeCantidad(conPausas(lector(4, 200))), "Muy corto para ser del lector");
        assertEquals(0, CajaController.digitosDeCantidad(List.of()));
        assertEquals(0, CajaController.digitosDeCantidad(List.of(5L)));
    }
}
