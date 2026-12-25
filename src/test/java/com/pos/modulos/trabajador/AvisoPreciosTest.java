package com.pos.modulos.trabajador;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.core.service.VentaService.CambioPrecio;
import java.util.List;
import org.junit.jupiter.api.Test;

/** El aviso de precio cambiado da la instrucción que corresponde a cómo se agrega cada producto. */
class AvisoPreciosTest {

    private static final CambioPrecio LECHE = new CambioPrecio("Leche entera 1 L", 2950, 3100, false);
    private static final CambioPrecio QUESO = new CambioPrecio("Queso fresco", 12000, 13000, true);

    @Test
    void porPiezaJuntaTodasLasPiezasEnElRenglonNuevo() {
        String t = CajaController.textoPreciosCambiados(List.of(LECHE));
        assertTrue(t.contains("deja con + en el renglón del precio nuevo todas las piezas"), t);
        assertFalse(t.contains("peso"), t);
    }

    @Test
    void aGranelCapturaSoloElPesoDelRenglonAnterior() {
        // A granel cada escaneo abre su propio renglón: sumar ahí los pesos duplicaría lo que ya estaba al precio nuevo
        String t = CajaController.textoPreciosCambiados(List.of(QUESO));
        assertTrue(t.endsWith(": agrégalo otra vez con el peso del renglón anterior y después quita ese renglón."), t);
        assertFalse(t.contains("deja con +"), t);
    }

    @Test
    void mezcladoDaLasDosInstrucciones() {
        String t = CajaController.textoPreciosCambiados(List.of(LECHE, QUESO));
        assertTrue(t.contains("Para cobrar el nuevo, por pieza: agrégalo otra vez, deja con +"), t);
        assertTrue(t.contains("; a granel: agrégalo otra vez con el peso del renglón anterior"), t);
    }
}
