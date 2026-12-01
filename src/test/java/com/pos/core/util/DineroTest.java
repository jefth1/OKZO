package com.pos.core.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class DineroTest {

    @Test
    void formatoDeMexico() {
        assertEquals("$1,234.50", Dinero.formato(123_450));
        assertEquals("$0.05", Dinero.formato(5));
        assertEquals("$398.00", Dinero.formato(39_800));
    }

    @Test
    void textoACentavos() {
        assertEquals(1250, Dinero.aCentavos("12.5"));
        assertEquals(123_450, Dinero.aCentavos("$1,234.50"));
        assertEquals(2000, Dinero.aCentavos(" 20 "));
        assertEquals(123_456_700, Dinero.aCentavos("1,234,567"));
        // La coma como decimal se rechaza: "12,50" NO puede volverse $1,250.00
        for (String malo : new String[]{null, "", "abc", "1.234", "-5", "1..2", "12,50", "1,2,3", "1,23",
                ",500", "99999999999999999999"}) {
            assertThrows(IllegalArgumentException.class, () -> Dinero.aCentavos(malo), "monto: " + malo);
        }
    }

    @Test
    void importeAGranelRedondeaAlCentavo() {
        // Queso a $180.00/kg × 0.350 kg = $63.00
        assertEquals(6300, Dinero.importePorPeso(18_000, 350));
        // $45.99/kg × 0.333 kg = 15.31467 → $15.31
        assertEquals(1531, Dinero.importePorPeso(4599, 333));
        // Medio centavo sube: $2.50/kg × 0.002 kg = 0.5 centavos → 1 centavo
        assertEquals(1, Dinero.importePorPeso(250, 2));
    }
}
