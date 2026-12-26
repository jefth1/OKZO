package com.pos.core.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Cuándo dos códigos de barras son el mismo, y cuándo uno se tecleó mal. */
class CodigosTest {

    @Test
    void losCerosDeLaIzquierdaNoCuentanEnUnNumeroLargo() {
        for (String mismo : List.of("12345678905", "012345678905", "0012345678905")) {
            assertEquals("12345678905", Codigos.sinCeros(mismo));
        }
        assertEquals(List.of("012345678905", "12345678905", "0012345678905", "00012345678905"),
                Codigos.formas("012345678905"), "Primero tal cual; hasta 14 números");
        // Una clave de la tienda, o una cantidad tecleada con cero, no es otra cosa que lo que dice
        for (String tal : List.of("05", "5", "00012", "0", "0000000", "0A1234567")) {
            assertEquals(tal, Codigos.sinCeros(tal));
            assertEquals(List.of(tal), Codigos.formas(tal));
        }
    }

    @Test
    void unNumeroMalTecleadoSeNota() {
        for (String bien : List.of("012345678905", "7501000000302", "0012345678905", "12345670")) {
            assertTrue(Codigos.cuadra(bien), bien);
        }
        for (String mal : List.of("012345678906", "7501000000320", "12345671")) {
            assertFalse(Codigos.cuadra(mal), mal);
        }
        for (String deLaTienda : List.of("", "5", "6603", "CHILE-SECO", "01234565", "123456789")) {
            assertTrue(Codigos.cuadra(deLaTienda), deLaTienda);
        }
    }
}
