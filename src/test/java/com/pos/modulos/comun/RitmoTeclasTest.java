package com.pos.modulos.comun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.scene.input.KeyCode;
import org.junit.jupiter.api.Test;

/** Qué tecleó una mano y qué mandó el lector; y una tecla que se queda apretada. */
class RitmoTeclasTest {

    private static RitmoTeclas conPausas(long... pausas) {
        RitmoTeclas r = new RitmoTeclas();
        long t = 1_000;
        r.tecla(t);
        for (long p : pausas) {
            t += p;
            r.tecla(t);
        }
        return r;
    }

    @Test
    void elLectorMandaTodoDeCorrido() {
        assertEquals(4, conPausas(8, 9, 8).deCorrido());
        assertEquals(3, conPausas(300, 8, 9).deCorrido(), "Un número a mano y después el lector");
        assertEquals(1, conPausas(150, 160, 140).deCorrido(), "Todo a mano");
        assertEquals(0, new RitmoTeclas().deCorrido());
        RitmoTeclas r = conPausas(8, 9);
        r.reiniciar();
        assertEquals(0, r.cuantas());
        assertFalse(r.sigueDeCorrido());
    }

    @Test
    void unaTeclaApretadaValeUnaVezHastaSoltarla() {
        TeclaSostenida t = TeclaSostenida.nueva();
        assertFalse(t.repetida(KeyCode.ENTER, 0));
        assertTrue(t.repetida(KeyCode.ENTER, 500));
        assertTrue(t.repetida(KeyCode.ENTER, 530));
        t.soltar(KeyCode.ENTER);
        assertFalse(t.repetida(KeyCode.ENTER, 600), "La soltó y la volvió a presionar");
        t.soltar(KeyCode.DIGIT5);
        assertTrue(t.repetida(KeyCode.ENTER, 640), "Soltar otra tecla no cuenta");
        assertFalse(t.repetida(KeyCode.F12, 660));
        assertFalse(t.repetida(KeyCode.F12, 5_000), "Se perdió el aviso de que la soltaron");
    }
}
