package com.pos.core.tema;

import com.pos.core.tema.Opciones.Densidad;
import com.pos.core.tema.Opciones.ModoColor;
import com.pos.core.tema.Opciones.ModoPantalla;
import com.pos.core.tema.Opciones.Navegacion;
import com.pos.core.tema.Opciones.TamanoLetra;

/**
 * Apariencia completa elegida por un usuario. Es inmutable: cada cambio crea una copia
 * con el método {@code con...} correspondiente.
 */
public record Apariencia(
        Estacion estacion,
        ModoColor modo,
        TamanoLetra letra,
        Densidad densidad,
        Navegacion navegacion,
        ModoPantalla pantalla) {

    /** Apariencia de la tienda: se usa en la configuración inicial, el login y como punto de partida. */
    public static final Apariencia PREDETERMINADA = new Apariencia(
            Estacion.INVIERNO, ModoColor.CLARO, TamanoLetra.NORMAL,
            Densidad.COMODA, Navegacion.MENU_LATERAL, ModoPantalla.MAXIMIZADA);

    public Paleta paleta() {
        return estacion.paleta(modo);
    }

    public Apariencia conEstacion(Estacion e) {
        return new Apariencia(e, modo, letra, densidad, navegacion, pantalla);
    }

    public Apariencia conModo(ModoColor m) {
        return new Apariencia(estacion, m, letra, densidad, navegacion, pantalla);
    }

    public Apariencia conLetra(TamanoLetra l) {
        return new Apariencia(estacion, modo, l, densidad, navegacion, pantalla);
    }

    public Apariencia conDensidad(Densidad d) {
        return new Apariencia(estacion, modo, letra, d, navegacion, pantalla);
    }

    public Apariencia conNavegacion(Navegacion n) {
        return new Apariencia(estacion, modo, letra, densidad, n, pantalla);
    }

    public Apariencia conPantalla(ModoPantalla p) {
        return new Apariencia(estacion, modo, letra, densidad, navegacion, p);
    }
}
