package com.pos.modulos.trabajador;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.core.model.Unidad;
import org.junit.jupiter.api.Test;

/** El número que se teclea en Caja: qué cabe, cuánto vale y cuándo se avisa. */
class NumeroTecleadoTest {

    private static NumeroTecleado con(Unidad unidad, String texto) {
        NumeroTecleado n = new NumeroTecleado();
        texto.chars().forEach(l -> n.agregar(unidad, String.valueOf((char) l)));
        return n;
    }

    @Test
    void enPiezasCabenTresDigitos() {
        assertTrue(con(Unidad.PIEZA, "").cabe(Unidad.PIEZA, "9"));
        assertFalse(con(Unidad.PIEZA, "").cabe(Unidad.PIEZA, "0"), "Un código que empieza con cero");
        assertFalse(con(Unidad.PIEZA, "123").cabe(Unidad.PIEZA, "4"), "Con el cuarto ya es un código");
        assertFalse(con(Unidad.PIEZA, "1").cabe(Unidad.PIEZA, "."));
        assertFalse(con(Unidad.PIEZA, "1").cabe(Unidad.PIEZA, "*"));
        assertEquals(12_000, con(Unidad.PIEZA, "12").milesimas(Unidad.PIEZA));
        assertEquals(0, con(Unidad.PIEZA, "abc").milesimas(Unidad.PIEZA));
    }

    @Test
    void elPesoAceptaPuntoOComa() {
        assertEquals("0.35", con(Unidad.KG, "0,35").texto());
        assertEquals(350, con(Unidad.KG, "0,35").milesimas(Unidad.KG));
        assertEquals(350, con(Unidad.KG, ".350").milesimas(Unidad.KG));
        assertEquals(2_000, con(Unidad.KG, "2.").milesimas(Unidad.KG));
        assertTrue(con(Unidad.KG, "12").cabe(Unidad.KG, ","));
        assertFalse(con(Unidad.KG, "0.350").cabe(Unidad.KG, "7"), "Más de tres decimales ya no es un peso");
    }

    @Test
    void loPocoComunSeAvisaYLoImposibleSeExplica() {
        assertNull(NumeroTecleado.extrano(Unidad.PIEZA, 99_000, "Dulces"));
        assertEquals("Quedaron 150 de «Dulces». Si no son tantos, teclea cuántos son y Enter.",
                NumeroTecleado.extrano(Unidad.PIEZA, 150_000, "Dulces"));
        assertNull(NumeroTecleado.extrano(Unidad.KG, 9_999, "Limón"));
        assertEquals("Quedaron 35.000 kg de «Limón». Si eran gramos, teclea 0.035 y Enter.",
                NumeroTecleado.extrano(Unidad.KG, 35_000, "Limón"));
        assertEquals("Quedaron 12.500 kg de «Limón». Si no son tantos, teclea cuántos son y Enter.",
                NumeroTecleado.extrano(Unidad.KG, 12_500, "Limón"));
        assertNull(NumeroTecleado.problema(Unidad.KG, 100_000));
        assertEquals("Son demasiados kilos: el máximo es 100. Si eran gramos, teclea 0.350 y Enter.",
                NumeroTecleado.problema(Unidad.KG, 350_000));
    }
}
