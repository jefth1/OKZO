package com.pos.modulos.trabajador;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.modulos.trabajador.CajaController.Franja;
import com.pos.modulos.trabajador.CajaController.Intento;
import org.junit.jupiter.api.Test;

/** La franja de respaldo de la Caja (1.0.1 · G1b): estado del servicio y, si no se puede leer, el último resultado. */
class FranjaRespaldoTest {

    @Test
    void conLaBitacoraLegibleMandaElEstadoDelServicio() {
        assertEquals(Franja.OCULTA, CajaController.franja(false, false, false, false, Intento.FALLIDO));
        assertEquals(CajaController.GUARDANDO, CajaController.franja(true, true, false, false, Intento.NINGUNO).texto());
        Franja pendiente = CajaController.franja(true, false, false, false, Intento.NINGUNO);
        assertEquals(CajaController.PENDIENTE, pendiente.texto());
        assertTrue(pendiente.conReintento());
        assertEquals(CajaController.SIGUE_PENDIENTE, CajaController.franja(true, false, false, true, Intento.FALLIDO).texto());
    }

    @Test
    void guardadoSinConstanciaLoExplicaYDejaReintentar() {
        Franja f = CajaController.franja(true, false, true, false, Intento.NINGUNO);
        assertEquals(CajaController.SIN_CONSTANCIA, f.texto());
        assertTrue(f.esFallo());
        assertTrue(f.conReintento(), "El fallo de anotar puede ser pasajero");
    }

    @Test
    void sinPoderLeerLaBitacoraNoOcultaNiAtribuyeYOfreceReintentar() {
        // Sin bitácora no se sabe qué corte cubre la copia (pudo ser la de un corte anterior)
        for (Intento i : new Intento[] {Intento.CONFIRMADO, Intento.SIN_CONSTANCIA, Intento.FALLIDO}) {
            Franja f = CajaController.franja(null, false, false, false, i);
            assertEquals(CajaController.PENDIENTE, f.texto(), i.name());
            assertTrue(f.conReintento());
        }
        assertNull(CajaController.franja(null, false, false, false, Intento.NINGUNO), "Sin datos no se cambia nada");
        // Con otro respaldo en curso se sigue viendo «Guardando…», sin botón, aunque la bitácora no se lea
        Franja enCurso = CajaController.franja(null, true, false, false, Intento.FALLIDO);
        assertEquals(CajaController.GUARDANDO, enCurso.texto());
        assertTrue(!enCurso.conReintento());
    }

    @Test
    void elResultadoLlegaDelServicioAunqueLoHayaLanzadoOtraCaja() {
        assertEquals(Intento.NINGUNO, Intento.de(java.util.Optional.empty()));
        assertEquals(Intento.SIN_CONSTANCIA, Intento.de(java.util.Optional.of(
                com.pos.core.service.RespaldoService.FinTrasCorte.SIN_CONSTANCIA)));
        // La Caja del siguiente cajero mostraba «Guardando…»; termina y la bitácora no se lee: no se queda colgada
        Franja f = CajaController.franja(null, false, false, false, Intento.de(java.util.Optional.of(
                com.pos.core.service.RespaldoService.FinTrasCorte.SIN_CONSTANCIA)));
        assertEquals(CajaController.PENDIENTE, f.texto());
        assertTrue(f.conReintento());
    }

    @Test
    void unaCopiaSinConstanciaQueNoContieneElUltimoCorteNoSeLeAtribuye() {
        // El servicio dice que esa copia no cubre el último corte (sinConstancia false): aviso general
        assertEquals(CajaController.PENDIENTE,
                CajaController.franja(true, false, false, false, Intento.SIN_CONSTANCIA).texto());
    }
}
